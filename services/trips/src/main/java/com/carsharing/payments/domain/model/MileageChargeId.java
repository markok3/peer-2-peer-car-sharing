package com.carsharing.payments.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** A mileage charge's id: the id of the booking whose extra kilometres it charges, so a trip is charged once. */
@Embeddable
public record MileageChargeId(UUID value) implements Serializable {

    public MileageChargeId {
        Guard.notNull(value, "MileageChargeId");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
