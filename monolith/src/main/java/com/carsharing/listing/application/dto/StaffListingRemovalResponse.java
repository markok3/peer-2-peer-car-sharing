package com.carsharing.listing.application.dto;

import java.time.Instant;
import java.util.UUID;

/** The removal as staff see it: also who removed it and the status it goes back to (support v6). */
public record StaffListingRemovalResponse(String reason, String statement, UUID removedBy, Instant removedAt,
                                          String statusBefore) {
}
