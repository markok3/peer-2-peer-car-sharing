package com.carsharing.shared.audit.events;

import com.carsharing.shared.audit.RecordedStaffAction;
import com.carsharing.shared.audit.enums.StaffActionKind;
import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * A staff request an extracted service recorded for the staff audit log (D10, {@code app.audit.staff-actions.sink=kafka}).
 * The deployable that keeps the log stores it in {@code audit.staff_actions}; keyed by the staff member, so one
 * member's actions stay in order. Published only by services with the Kafka sink; the monolith writes its own entries
 * directly.
 */
@Externalized("carsharing.audit.staff-actions::#{staffId()}")
public record StaffActionRecorded(
        UUID eventId,
        Instant occurredAt,
        UUID staffId,
        String staffName,
        StaffActionKind kind,
        String action,
        String httpMethod,
        String route,
        String path,
        String targetKind,
        String targetId,
        UUID caseId,
        int status,
        String details,
        String clientIp
) implements DomainEvent {

    public static StaffActionRecorded of(RecordedStaffAction action) {
        return new StaffActionRecorded(UUID.randomUUID(), action.occurredAt(), action.staffId(), action.staffName(),
                action.kind(), action.action(), action.httpMethod(), action.route(), action.path(),
                action.targetKind(), action.targetId(), action.caseId(), action.status(), action.details(),
                action.clientIp());
    }
}
