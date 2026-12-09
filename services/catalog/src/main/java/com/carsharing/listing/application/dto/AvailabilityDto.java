package com.carsharing.listing.application.dto;

import com.carsharing.listing.domain.enums.AdvanceNotice;
import com.carsharing.listing.domain.enums.BookingMode;

public record AvailabilityDto(AdvanceNotice advanceNotice, int minTripDays, int maxTripDays, BookingMode bookingMode) {
}
