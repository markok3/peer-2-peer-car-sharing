package com.carsharing.messaging.application.service;

import com.carsharing.messaging.application.port.PresenceChanged;
import com.carsharing.messaging.domain.event.ConversationRead;
import com.carsharing.messaging.domain.event.MessagePhotosChanged;
import com.carsharing.messaging.domain.event.MessageReactionChanged;
import com.carsharing.messaging.events.ConversationStarted;
import com.carsharing.messaging.events.MessageSent;

/** Turns Messaging's own events into pushes to the participants' open sessions. Used by listeners only. */
public interface IRealtimeService {

    void conversationStarted(ConversationStarted event);

    void messageSent(MessageSent event);

    void reactionChanged(MessageReactionChanged event);

    void photosChanged(MessagePhotosChanged event);

    void conversationRead(ConversationRead event);

    void presenceChanged(PresenceChanged change);
}
