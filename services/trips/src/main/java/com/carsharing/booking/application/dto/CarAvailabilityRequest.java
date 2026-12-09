package com.carsharing.booking.application.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Which of these cars are taken between {@code startDate} (inclusive) and {@code endDate} (exclusive)? One batched
 * question per search (migration D2), asked by the catalog service.
 */
public record CarAvailabilityRequest(@NotNull @Size(max = 1000) List<UUID> listingIds, @NotNull LocalDate startDate,
                                     @NotNull LocalDate endDate) {
}
