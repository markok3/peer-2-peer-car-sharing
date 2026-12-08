package com.carsharing.shared.audit;

import com.carsharing.shared.audit.enums.StaffActionKind;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

/** Filters of the staff audit log; each is a no-op when its value is missing. */
public final class StaffActionSpecifications {

    private StaffActionSpecifications() {
    }

    public static Specification<StaffAction> byStaff(UUID staffId) {
        return (root, query, cb) -> Objects.isNull(staffId) ? null : cb.equal(root.get("staffId"), staffId);
    }

    public static Specification<StaffAction> aboutTarget(String targetId) {
        return (root, query, cb) -> Objects.isNull(targetId) || targetId.isBlank() ? null
                : cb.equal(root.get("targetId"), targetId.trim());
    }

    public static Specification<StaffAction> ofTargetKind(String targetKind) {
        return (root, query, cb) -> Objects.isNull(targetKind) || targetKind.isBlank() ? null
                : cb.equal(root.get("targetKind"), targetKind.trim());
    }

    public static Specification<StaffAction> ofKind(StaffActionKind kind) {
        return (root, query, cb) -> Objects.isNull(kind) ? null : cb.equal(root.get("kind"), kind);
    }

    public static Specification<StaffAction> fromCase(UUID caseId) {
        return (root, query, cb) -> Objects.isNull(caseId) ? null : cb.equal(root.get("caseId"), caseId);
    }

    public static Specification<StaffAction> notBefore(Instant from) {
        return (root, query, cb) -> Objects.isNull(from) ? null
                : cb.greaterThanOrEqualTo(root.get("occurredAt"), from);
    }

    public static Specification<StaffAction> before(Instant to) {
        return (root, query, cb) -> Objects.isNull(to) ? null : cb.lessThan(root.get("occurredAt"), to);
    }
}
