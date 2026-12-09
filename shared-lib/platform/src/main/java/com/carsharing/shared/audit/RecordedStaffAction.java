package com.carsharing.shared.audit;

import com.carsharing.shared.audit.enums.StaffActionKind;
import java.time.Instant;
import java.util.UUID;

/** One entry of the staff audit log as the recorder saw it, before it goes to a {@link IStaffActionSink}. */
public record RecordedStaffAction(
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
        String clientIp,
        Instant occurredAt
) {
}
