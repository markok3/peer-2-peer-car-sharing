package com.carsharing.shared.audit;

import com.carsharing.shared.audit.enums.StaffActionKind;
import java.time.Instant;
import java.util.UUID;

/** One staff audit log entry as supervisors read it. */
public record StaffActionResponse(UUID id, Instant occurredAt, UUID staffId, String staffName, StaffActionKind kind,
                                  String action, String httpMethod, String path, String targetKind, String targetId,
                                  UUID caseId, int status, boolean succeeded, String details, String clientIp) {

    public static StaffActionResponse of(StaffAction action) {
        return new StaffActionResponse(action.getId(), action.getOccurredAt(), action.getStaffId(),
                action.getStaffName(), action.getKind(), action.getAction(), action.getHttpMethod(),
                action.getPath(), action.getTargetKind(), action.getTargetId(), action.getCaseId(),
                action.getStatus(), action.isSucceeded(), action.getDetails(), action.getClientIp());
    }
}
