package com.carsharing.booking.application.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/**
 * @param startDate the first blocked day
 * @param endDate   the day the car is free again (not blocked)
 * @param note      only the host sees it
 */
public record BlockDatesRequest(@NotNull LocalDate startDate, @NotNull LocalDate endDate,
                                @Size(max = 200) String note) {
}
