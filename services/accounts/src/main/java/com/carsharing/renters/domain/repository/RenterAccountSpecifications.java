package com.carsharing.renters.domain.repository;

import com.carsharing.renters.domain.enums.RenterStatus;
import com.carsharing.renters.domain.model.RenterAccount;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

/** Staff searches of renter accounts (support v6). */
public final class RenterAccountSpecifications {

    private RenterAccountSpecifications() {
    }

    /**
     * Part of the first name, last name, full name or email (case ignored), or exactly the account id. A blank query
     * matches every account.
     */
    public static Specification<RenterAccount> matching(String query) {
        return (root, criteria, cb) -> {
            if (Objects.isNull(query) || query.isBlank()) {
                return null;
            }
            String text = query.strip();
            try {
                UUID id = UUID.fromString(text);
                return cb.equal(root.get("id").get("value"), id);
            } catch (IllegalArgumentException notAnId) {
                String like = "%" + text.toLowerCase(Locale.ROOT).replace("%", "\\%").replace("_", "\\_") + "%";
                var first = cb.lower(root.get("name").get("firstName"));
                var last = cb.lower(root.get("name").get("lastName"));
                return cb.or(cb.like(first, like, '\\'), cb.like(last, like, '\\'),
                        cb.like(cb.concat(cb.concat(first, " "), last), like, '\\'),
                        cb.like(cb.lower(root.get("email").get("value")), like, '\\'));
            }
        };
    }

    public static Specification<RenterAccount> withStatus(RenterStatus status) {
        return (root, criteria, cb) -> Objects.isNull(status) ? null : cb.equal(root.get("status"), status);
    }
}
