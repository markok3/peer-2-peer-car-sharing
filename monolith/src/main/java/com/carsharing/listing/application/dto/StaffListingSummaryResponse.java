package com.carsharing.listing.application.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/** A row of the staff listing search (support v6). */
public record StaffListingSummaryResponse(UUID id, UUID hostId, String status, String carName, String city,
                                          String thumbnailUrl, MoneyDto dailyPrice, LocalDateTime createdAt) {
}
