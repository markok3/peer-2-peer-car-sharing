package com.carsharing.renters.application.dto;

import java.time.LocalDateTime;
import java.util.UUID;

/** One renter in a staff search (support v6). */
public record RenterSummaryResponse(UUID id, String firstName, String lastName, String email, String status,
                                    boolean licenseVerified, LocalDateTime createdAt) {
}
