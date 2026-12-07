package com.carsharing.messaging.application.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * One side of a conversation as the other side sees it.
 *
 * @param role             {@code RENTER} or {@code HOST}
 * @param lastSeenAt       when they were last online; {@code null} while online or unknown
 * @param lastReadSequence their read marker: my messages up to it are read
 * @param photoUrl         their profile photo's thumbnail, {@code null} when they have none (renters: always)
 */
public record ParticipantResponse(String role, UUID accountId, String name, boolean online, Instant lastSeenAt,
                                  long lastReadSequence, String photoUrl) {
}
