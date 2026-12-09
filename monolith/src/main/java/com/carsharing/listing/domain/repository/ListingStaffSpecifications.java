package com.carsharing.listing.domain.repository;

import com.carsharing.listing.domain.enums.ListingStatus;
import com.carsharing.listing.domain.model.Listing;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

/** Staff searches of listings (support v6), in any status. */
public final class ListingStaffSpecifications {

    private ListingStaffSpecifications() {
    }

    /** Exactly the listing id, or part of the make, model, make and model, or city (case ignored). Blank: all. */
    public static Specification<Listing> matching(String query) {
        return (root, criteria, cb) -> {
            if (Objects.isNull(query) || query.isBlank()) {
                return null;
            }
            String text = query.strip();
            try {
                return cb.equal(root.get("id").get("value"), UUID.fromString(text));
            } catch (IllegalArgumentException notAnId) {
                String like = "%" + text.toLowerCase(Locale.ROOT).replace("%", "\\%").replace("_", "\\_") + "%";
                var make = cb.lower(root.get("car").get("make"));
                var model = cb.lower(root.get("car").get("model"));
                return cb.or(cb.like(make, like, '\\'), cb.like(model, like, '\\'),
                        cb.like(cb.concat(cb.concat(make, " "), model), like, '\\'),
                        cb.like(cb.lower(root.get("location").get("city")), like, '\\'));
            }
        };
    }

    public static Specification<Listing> ofHost(UUID hostId) {
        return (root, criteria, cb) -> Objects.isNull(hostId) ? null : cb.equal(root.get("hostId").get("value"), hostId);
    }

    public static Specification<Listing> withStatus(ListingStatus status) {
        return (root, criteria, cb) -> Objects.isNull(status) ? null : cb.equal(root.get("status"), status);
    }
}
