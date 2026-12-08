package com.carsharing.listing.application.dto;

import java.time.Instant;

/** Why our team removed the listing (support v6); on the host's and staff's listing responses. */
public record ListingRemovalResponse(String reason, String statement, Instant removedAt) {
}
