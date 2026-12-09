package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.OdometerRange;

public record CarConditionDto(OdometerRange odometer, boolean cleanTitle) {
}
