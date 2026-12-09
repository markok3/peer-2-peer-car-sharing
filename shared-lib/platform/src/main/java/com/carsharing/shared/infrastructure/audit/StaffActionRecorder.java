package com.carsharing.shared.infrastructure.audit;

import com.carsharing.shared.audit.StaffAction;
import com.carsharing.shared.audit.IStaffActionSink;
import com.carsharing.shared.audit.RecordedStaffAction;
import com.carsharing.shared.audit.enums.StaffActionKind;
import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.shared.security.CurrentUser;
import com.carsharing.shared.security.enums.AccountKind;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;
import org.springframework.web.util.ContentCachingRequestWrapper;

/**
 * Writes the staff audit log (support v6): every staff request under {@code /api/v1/admin/**} that may change
 * something ({@link StaffActionKind#CHANGE}, also when refused), searches for records ({@code q=},
 * {@link StaffActionKind#SEARCH}) and opening one record ({@link StaffActionKind#VIEW}, at most once per staff member
 * and record every {@link #VIEW_AGAIN_AFTER}, so a page that polls is recorded once). Lists and queues are not
 * recorded.
 * <p>
 * Runs inside Spring Security's filter chain (after it, by order), so the staff member is known; requests Security
 * refused (401, 403) never reach it. The entry is written after the response, in its own transaction; a failure to
 * write it is logged and never fails the staff member's request. Where it is written is the {@link IStaffActionSink}'s
 * business (migration step 3, D10): the local table, or Kafka for an extracted service.
 */
@Slf4j
@Component
@Order(Ordered.LOWEST_PRECEDENCE - 10)
@RequiredArgsConstructor
public class StaffActionRecorder extends OncePerRequestFilter {

    static final String ADMIN_PREFIX = "/api/v1/admin/";
    static final String CASE_HEADER = "X-Support-Case";
    static final Duration VIEW_AGAIN_AFTER = Duration.ofMinutes(10);
    private static final int MAX_REMEMBERED_VIEWS = 10_000;
    private static final Pattern VARIABLE = Pattern.compile("\\{([^}]+)}");

    private final IStaffActionSink sink;
    private final Map<String, Instant> recentViews = new ConcurrentHashMap<>();
    private final Clock clock = Clock.systemUTC();

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith(ADMIN_PREFIX);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        ContentCachingRequestWrapper cached = new ContentCachingRequestWrapper(request, StaffAction.MAX_DETAILS);
        try {
            chain.doFilter(cached, response);
        } finally {
            try {
                record(cached, response.getStatus());
            } catch (RuntimeException e) {
                log.error("Could not write the staff audit log for {} {}", request.getMethod(),
                        request.getRequestURI(), e);
            }
        }
    }

    private void record(ContentCachingRequestWrapper request, int status) {
        Optional<AuthenticatedUser> staff = CurrentUser.find().filter(user -> user.kind() == AccountKind.STAFF);
        if (staff.isEmpty()) {
            return;
        }
        String route = Objects.requireNonNullElse(
                (String) request.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE),
                request.getRequestURI());
        @SuppressWarnings("unchecked")
        Map<String, String> variables = Objects.requireNonNullElse(
                (Map<String, String>) request.getAttribute(HandlerMapping.URI_TEMPLATE_VARIABLES_ATTRIBUTE),
                Map.of());
        Optional<StaffActionKind> kind = kindOf(request, route);
        if (kind.isEmpty()) {
            return;
        }
        Route parsed = Route.parse(route, variables);
        Instant now = clock.instant();
        if (kind.get() == StaffActionKind.VIEW && seenRecently(staff.get().id(), parsed, now)) {
            return;
        }
        UUID caseId = caseOf(request, parsed);
        String details = switch (kind.get()) {
            case CHANGE -> body(request);
            case SEARCH -> request.getQueryString();
            case VIEW -> null;
        };
        sink.record(new RecordedStaffAction(staff.get().id(), nameOf(staff.get()), kind.get(),
                parsed.action(kind.get()), request.getMethod(), cut(route, 300), cut(request.getRequestURI(), 500),
                parsed.targetKind(), parsed.targetId(), caseId, status, cut(details, StaffAction.MAX_DETAILS),
                cut(request.getRemoteAddr(), 100), now));
    }

    private static Optional<StaffActionKind> kindOf(HttpServletRequest request, String route) {
        String method = request.getMethod();
        if ("OPTIONS".equals(method) || "HEAD".equals(method)) {
            return Optional.empty();
        }
        if (!"GET".equals(method)) {
            return Optional.of(StaffActionKind.CHANGE);
        }
        if (route.startsWith(ADMIN_PREFIX + "audit-log")) {
            return Optional.of(StaffActionKind.SEARCH);
        }
        String query = request.getParameter("q");
        if (Objects.nonNull(query) && !query.isBlank()) {
            return Optional.of(StaffActionKind.SEARCH);
        }
        return route.endsWith("}") ? Optional.of(StaffActionKind.VIEW) : Optional.empty();
    }

    private boolean seenRecently(UUID staffId, Route route, Instant now) {
        String key = staffId + "|" + route.targetKind() + "|" + route.targetId();
        Instant last = recentViews.get(key);
        if (Objects.nonNull(last) && last.plus(VIEW_AGAIN_AFTER).isAfter(now)) {
            return true;
        }
        if (recentViews.size() > MAX_REMEMBERED_VIEWS) {
            recentViews.entrySet().removeIf(entry -> entry.getValue().plus(VIEW_AGAIN_AFTER).isBefore(now));
        }
        recentViews.put(key, now);
        return false;
    }

    private static UUID caseOf(HttpServletRequest request, Route route) {
        Optional<UUID> header = uuid(request.getHeader(CASE_HEADER));
        if (header.isPresent()) {
            return header.get();
        }
        return "support.cases".equals(route.targetKind()) ? uuid(route.targetId()).orElse(null) : null;
    }

    private static String body(ContentCachingRequestWrapper request) {
        byte[] content = request.getContentAsByteArray();
        return content.length == 0 ? null : new String(content, StandardCharsets.UTF_8);
    }

    private static String nameOf(AuthenticatedUser staff) {
        String name = String.join(" ", List.of(Objects.requireNonNullElse(staff.firstName(), ""),
                Objects.requireNonNullElse(staff.lastName(), ""))).trim();
        return cut(name.isEmpty() ? staff.email() : name, 200);
    }

    private static Optional<UUID> uuid(String value) {
        if (Objects.isNull(value) || value.isBlank()) {
            return Optional.empty();
        }
        try {
            return Optional.of(UUID.fromString(value.trim()));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    private static String cut(String value, int max) {
        return Objects.isNull(value) || value.length() <= max ? value : value.substring(0, max);
    }

    /**
     * A route under {@code /api/v1/admin/}, split into what it is about and what was done:
     * {@code renters/{renterId}/suspension} is about {@code renters} {@code <renterId>}, action
     * {@code renters.suspension}; {@code support/cases/{caseId}/replies} is about {@code support.cases}, action
     * {@code support.cases.replies}.
     */
    record Route(String targetKind, String targetId, List<String> words) {

        static Route parse(String route, Map<String, String> variables) {
            String rest = route.startsWith(ADMIN_PREFIX) ? route.substring(ADMIN_PREFIX.length()) : route;
            List<String> before = new ArrayList<>();
            List<String> words = new ArrayList<>();
            String targetId = null;
            for (String segment : rest.split("/")) {
                if (segment.isBlank()) {
                    continue;
                }
                Matcher variable = VARIABLE.matcher(segment);
                if (variable.matches()) {
                    if (Objects.isNull(targetId)) {
                        targetId = variables.get(variable.group(1));
                    }
                    continue;
                }
                if (Objects.isNull(targetId)) {
                    before.add(segment);
                }
                words.add(segment);
            }
            String targetKind = before.isEmpty() ? null : cut(String.join(".", before), 50);
            return new Route(targetKind, cut(targetId, 100), words);
        }

        String action(StaffActionKind kind) {
            String base = String.join(".", words);
            String action = switch (kind) {
                case VIEW -> base + ".view";
                case SEARCH -> base + ".search";
                case CHANGE -> base;
            };
            return cut(action, 200);
        }
    }
}
