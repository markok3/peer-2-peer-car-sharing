package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.AdvanceNotice;

public record AvailabilityDto(AdvanceNotice advanceNotice, int minTripDays, int maxTripDays) {
}
