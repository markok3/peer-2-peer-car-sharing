package com.carsharing.listing.domain.model;

import com.carsharing.listing.domain.enums.OdometerRange;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/**
 * What the host declares about the car's history in the "Your car" step.
 *
 * @param cleanTitle the car has never been declared a total loss (salvage, rebuilt, flood and similar titles)
 */
@Embeddable
public record CarCondition(@Enumerated(EnumType.STRING) OdometerRange odometer, boolean cleanTitle) {

    public CarCondition {
        Guard.notNull(odometer, "odometer");
    }
}
