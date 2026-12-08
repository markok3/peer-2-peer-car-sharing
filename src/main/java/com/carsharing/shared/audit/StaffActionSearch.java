package com.carsharing.shared.audit;

import com.carsharing.shared.audit.enums.StaffActionKind;
import java.time.Instant;
import java.util.UUID;

/** Filters of a staff audit log search; every field is optional. */
public record StaffActionSearch(UUID staffId, String targetKind, String targetId, UUID caseId, StaffActionKind kind,
                                Instant from, Instant to) {
}
