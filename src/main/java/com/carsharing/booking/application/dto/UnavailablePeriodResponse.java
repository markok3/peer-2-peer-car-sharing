package com.carsharing.booking.application.dto;

import java.time.LocalDate;

/**
 * Days a car cannot be picked up: from {@code startDate} up to the day before {@code endDate}. {@code endDate} is a
 * return day, so a new trip may end on {@code startDate} or start on {@code endDate}.
 */
public record UnavailablePeriodResponse(LocalDate startDate, LocalDate endDate) {
}
