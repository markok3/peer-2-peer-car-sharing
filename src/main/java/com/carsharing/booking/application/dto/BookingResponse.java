package com.carsharing.booking.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.UUID;

public record BookingResponse(
        UUID id,
        UUID listingId,
        UUID renterId,
        UUID hostId,
        LocalDate startDate,
        LocalDate endDate,
        long days,
        BigDecimal totalPriceAmount,
        String totalPriceCurrency,
        String status
) {
}
