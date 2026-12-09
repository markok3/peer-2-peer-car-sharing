package com.carsharing.booking.application.dto;

import java.math.BigDecimal;
import java.util.UUID;

/**
 * One of the host's cars as Booking knows it, for picking a calendar.
 *
 * @param bookable false while the car is paused or delisted
 */
public record HostCarResponse(UUID listingId, String carName, String thumbnailUrl, BigDecimal dailyPriceAmount,
                              String dailyPriceCurrency, String bookingMode, boolean bookable) {
}
