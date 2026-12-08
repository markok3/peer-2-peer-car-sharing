package com.carsharing.shared.audit;

import com.carsharing.shared.audit.enums.StaffActionKind;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * One entry of the staff audit log (support v6): a staff member changed something, searched for accounts or opened one
 * record. Technical, like {@link AuditRevision}: written once by {@code StaffActionRecorder} and never changed (the
 * table refuses updates and deletes), so it has no version, soft delete or Envers history.
 */
@Entity
@Table(name = "staff_actions", schema = "audit")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class StaffAction {

    public static final int MAX_DETAILS = 2000;

    @Id
    private UUID id;

    private Instant occurredAt;

    private UUID staffId;

    private String staffName;

    @Enumerated(EnumType.STRING)
    private StaffActionKind kind;

    /** What was done, from the route: {@code renters.suspension}, {@code bookings.cancellation}, {@code renters.view}. */
    private String action;

    private String httpMethod;

    /** The route pattern, for example {@code /api/v1/admin/renters/{renterId}/suspension}. */
    private String route;

    /** The path as called, with the ids. */
    private String path;

    /** What the action was about: {@code renters}, {@code hosts}, {@code listings}, {@code bookings}, ... */
    private String targetKind;

    private String targetId;

    /** The support case the staff member acted from, when the console sent it ({@code X-Support-Case}). */
    private UUID caseId;

    private int status;

    private boolean succeeded;

    /** The request's own words: the body of a change (reasons, statements, amounts) or a search's query string. */
    @Column(columnDefinition = "TEXT")
    private String details;

    private String clientIp;

    private StaffAction(UUID staffId, String staffName, StaffActionKind kind, String action, String httpMethod,
                        String route, String path, String targetKind, String targetId, UUID caseId, int status,
                        String details, String clientIp, Instant occurredAt) {
        this.id = UUID.randomUUID();
        this.staffId = staffId;
        this.staffName = staffName;
        this.kind = kind;
        this.action = action;
        this.httpMethod = httpMethod;
        this.route = route;
        this.path = path;
        this.targetKind = targetKind;
        this.targetId = targetId;
        this.caseId = caseId;
        this.status = status;
        this.succeeded = status < 400;
        this.details = details;
        this.clientIp = clientIp;
        this.occurredAt = occurredAt;
    }

    public static StaffAction recorded(UUID staffId, String staffName, StaffActionKind kind, String action,
                                       String httpMethod, String route, String path, String targetKind,
                                       String targetId, UUID caseId, int status, String details, String clientIp,
                                       Instant occurredAt) {
        return new StaffAction(staffId, staffName, kind, action, httpMethod, route, path, targetKind, targetId,
                caseId, status, details, clientIp, occurredAt);
    }
}
