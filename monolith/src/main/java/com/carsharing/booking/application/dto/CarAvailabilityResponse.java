package com.carsharing.booking.application.dto;

import java.util.Set;
import java.util.UUID;

/** The asked cars that are not free for the whole period (a car Booking has no calendar for is not free). */
public record CarAvailabilityResponse(Set<UUID> unavailableListingIds) {
}
