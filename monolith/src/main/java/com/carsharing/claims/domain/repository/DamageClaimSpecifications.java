package com.carsharing.claims.domain.repository;

import com.carsharing.claims.domain.enums.ClaimStatus;
import com.carsharing.claims.domain.model.DamageClaim;
import java.util.Collection;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

/**
 * Staff searches over damage claims: each filter is optional, and they combine with "and".
 */
public final class DamageClaimSpecifications {

    private DamageClaimSpecifications() {
    }

    public static Specification<DamageClaim> withStatusIn(Collection<ClaimStatus> statuses) {
        return (root, query, cb) -> Objects.isNull(statuses) || statuses.isEmpty()
                ? cb.conjunction()
                : root.get("status").in(statuses);
    }

    public static Specification<DamageClaim> aboutCar(UUID listingId) {
        return idEquals("listingId", listingId);
    }

    public static Specification<DamageClaim> filedBy(UUID hostId) {
        return idEquals("hostId", hostId);
    }

    public static Specification<DamageClaim> aboutRenter(UUID renterId) {
        return idEquals("renterId", renterId);
    }

    public static Specification<DamageClaim> aboutTrip(UUID bookingId) {
        return idEquals("bookingId", bookingId);
    }

    private static Specification<DamageClaim> idEquals(String attribute, UUID value) {
        return (root, query, cb) -> Objects.isNull(value)
                ? cb.conjunction()
                : cb.equal(root.get(attribute).get("value"), value);
    }
}
