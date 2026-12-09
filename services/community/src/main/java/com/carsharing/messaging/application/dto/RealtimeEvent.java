package com.carsharing.messaging.application.dto;

import java.util.UUID;

/**
 * What the WebSocket pushes to {@code /user/queue/messaging}.
 *
 * @param type           {@code MESSAGE_SENT} ({@link MessageResponse}), {@code REACTION_CHANGED}
 *                       ({@link MessageResponse}), {@code MESSAGE_UPDATED} ({@link MessageResponse}, a photo was
 *                       processed or rejected), {@code CONVERSATION_READ} ({@link ReadMarkerResponse}),
 *                       {@code PRESENCE_CHANGED} ({@link PresenceResponse}), {@code CONVERSATION_STARTED}
 *                       ({@link ConversationResponse})
 * @param conversationId the conversation it is about
 */
public record RealtimeEvent(String type, UUID conversationId, Object payload) {

    public static final String MESSAGE_SENT = "MESSAGE_SENT";
    public static final String REACTION_CHANGED = "REACTION_CHANGED";
    public static final String MESSAGE_UPDATED = "MESSAGE_UPDATED";
    public static final String CONVERSATION_READ = "CONVERSATION_READ";
    public static final String PRESENCE_CHANGED = "PRESENCE_CHANGED";
    public static final String CONVERSATION_STARTED = "CONVERSATION_STARTED";
}
