package com.carsharing.booking.application.dto;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

/**
 * One car's calendar as its host sees it for a window of days: confirmed trips, open requests and the host's blocks.
 *
 * @param bookings confirmed, ongoing and completed trips in the window
 * @param requests open requests in the window (they hold no dates)
 */
public record HostCalendarResponse(
        UUID listingId,
        String carName,
        String thumbnailUrl,
        BigDecimal dailyPriceAmount,
        String dailyPriceCurrency,
        String bookingMode,
        boolean bookable,
        List<BookingResponse> bookings,
        List<BookingResponse> requests,
        List<CalendarBlockResponse> blocks
) {
}
