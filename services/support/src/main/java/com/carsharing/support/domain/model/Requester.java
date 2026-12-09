package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.Guard;
import com.carsharing.support.domain.enums.RequesterKind;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.util.UUID;

/**
 * The account a case is about: a renter or a host (separate accounts, so the kind is part of the identity), with the
 * name staff see, copied when the case was opened.
 */
@Embeddable
public record Requester(@Enumerated(EnumType.STRING) RequesterKind kind, UUID accountId, String displayName) {

    public Requester {
        Guard.notNull(kind, "requester kind");
        Guard.notNull(accountId, "requester id");
        displayName = Guard.notBlank(displayName, "requester name");
    }

    public boolean is(RequesterKind otherKind, UUID otherId) {
        return kind == otherKind && accountId.equals(otherId);
    }
}
