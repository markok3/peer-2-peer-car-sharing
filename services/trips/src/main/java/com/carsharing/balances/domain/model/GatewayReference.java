package com.carsharing.balances.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;

/**
 * Value object: an object at the payout provider (a payout account, a transfer or a charged payment), as an opaque
 * reference. Only the provider adapter knows what it is; the domain, the API and the events never look inside.
 */
@Embeddable
public record GatewayReference(String value) {

    public GatewayReference {
        Guard.notBlank(value, "gateway reference");
        Guard.isTrue(value.length() <= 255, "gateway reference is too long");
    }

    @Override
    public String toString() {
        return value;
    }
}
