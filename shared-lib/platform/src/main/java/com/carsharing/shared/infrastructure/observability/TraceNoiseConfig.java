package com.carsharing.shared.infrastructure.observability;

import io.micrometer.observation.ObservationPredicate;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.server.observation.ServerRequestObservationContext;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Keeps traces to the work users cause (step 12 v8, docs/architecture/migration-step-12-kubernetes-v8-tracing-and-logs.md).
 * Every trace is kept (sampling 1.0), so without this Tempo would mostly hold Prometheus scraping
 * {@code /actuator/prometheus} every 30 s and the kubelet's probes every 10 to 15 s, per pod. Left out:
 * <ul>
 *   <li>{@code /actuator/**} requests and everything they do (a health check's Redis ping would otherwise start a
 *       trace of its own, its parent being left out);</li>
 *   <li>Spring Security's own spans ({@code spring.security.*}): a dozen filter spans per request that say only that
 *       the filters ran. A refused request still shows as its server span with status 401 or 403.</li>
 * </ul>
 * Metrics are not affected: they come from Micrometer meters, not from these observations' spans.
 */
@Configuration
public class TraceNoiseConfig {

    private static final String ACTUATOR = "/actuator";

    @Bean
    ObservationPredicate noActuatorOrSecurityFilterTraces() {
        return (name, context) -> {
            if (name.startsWith("spring.security.")) {
                return false;
            }
            if (context instanceof ServerRequestObservationContext server) {
                return !server.getCarrier().getRequestURI().startsWith(ACTUATOR);
            }
            return !insideActuatorRequest();
        };
    }

    private static boolean insideActuatorRequest() {
        return RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes request
                && request.getRequest().getRequestURI().startsWith(ACTUATOR);
    }
}
