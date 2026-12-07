package com.carsharing.messaging.application.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A message as the caller reads it.
 *
 * @param sequence   1, 2, 3... in the conversation: the history's cursor and what read markers point at
 * @param senderRole {@code RENTER}, {@code HOST} or {@code SYSTEM}
 * @param kind       {@code TEXT} or {@code NOTICE}
 * @param noticeKind notices only, for example {@code BOOKING_CONFIRMED}
 * @param text       the text, or the notice in the caller's own wording
 * @param bookingId  notices only: the booking it is about
 */
public record MessageResponse(UUID id, UUID conversationId, long sequence, String senderRole, String kind,
                              String noticeKind, String text, UUID bookingId, Instant sentAt,
                              List<ReactionResponse> reactions) {
}
