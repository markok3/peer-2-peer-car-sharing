package com.carsharing.booking.application.dto;

import java.time.LocalDate;
import java.util.UUID;

/**
 * @param endDate the day the car is free again
 */
public record CalendarBlockResponse(UUID id, LocalDate startDate, LocalDate endDate, String note) {
}
