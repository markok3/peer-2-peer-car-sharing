package com.carsharing.messaging.application.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A conversation as the caller sees it, for the inbox and the chat header.
 *
 * @param myRole             the caller's side: {@code RENTER} or {@code HOST}
 * @param counterpart        the other side, with presence and their read marker
 * @param myLastReadSequence the caller's read marker
 * @param lastSequence       the newest message's sequence
 * @param unreadCount        messages after the caller's read marker
 * @param lastMessageSender  {@code RENTER}, {@code HOST} or {@code SYSTEM}; {@code null} before the first message
 * @param latestTrip         the booking with the latest pick-up day
 */
public record ConversationResponse(UUID id, String myRole, ParticipantResponse counterpart, long myLastReadSequence,
                                   long lastSequence, long unreadCount, String lastMessagePreview,
                                   String lastMessageSender, Instant lastActivityAt, TripReferenceResponse latestTrip,
                                   List<TripReferenceResponse> trips) {
}
