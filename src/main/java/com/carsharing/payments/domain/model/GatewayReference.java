package com.carsharing.payments.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;

/**
 * An object at the payment provider (a payer, a saved card, a hold), as an opaque string. Only the provider adapter
 * knows what it means; the domain only stores it and hands it back. Never shown in the API, events or logs other than
 * the adapter's.
 */
@Embeddable
public record GatewayReference(String value) {

    public GatewayReference {
        value = Guard.notBlank(value, "gatewayReference");
        Guard.isTrue(value.length() <= 255, "gatewayReference is too long");
    }

    @Override
    public String toString() {
        return value;
    }
}
