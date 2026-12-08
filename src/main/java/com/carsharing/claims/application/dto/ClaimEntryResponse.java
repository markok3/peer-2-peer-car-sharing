package com.carsharing.claims.application.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * One entry of a claim's timeline.
 *
 * @param author     {@code HOST}, {@code RENTER}, {@code STAFF} or {@code SYSTEM}
 * @param authorName staff names only for staff ({@code null} for the host and the renter: "our support team")
 * @param kind       an {@code EntryKind} name
 * @param internal   a staff note (only staff see them)
 */
public record ClaimEntryResponse(UUID id, int sequence, String author, UUID authorId, String authorName, String kind,
                                 String text, boolean internal, Instant postedAt) {
}
