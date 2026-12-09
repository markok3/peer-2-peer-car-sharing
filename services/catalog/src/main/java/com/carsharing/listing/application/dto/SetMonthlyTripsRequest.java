package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.MonthlySharingTarget;
import jakarta.validation.constraints.NotNull;

/** Step "Monthly trips": how many days a month the host wants to share the car. */
public record SetMonthlyTripsRequest(@NotNull MonthlySharingTarget target) {
}
