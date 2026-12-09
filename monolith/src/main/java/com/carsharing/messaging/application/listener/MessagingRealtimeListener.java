package com.carsharing.messaging.application.listener;

import com.carsharing.messaging.application.port.PresenceChanged;
import com.carsharing.messaging.application.service.IRealtimeService;
import com.carsharing.messaging.domain.event.ConversationRead;
import com.carsharing.messaging.domain.event.MessagePhotosChanged;
import com.carsharing.messaging.domain.event.MessageReactionChanged;
import com.carsharing.messaging.events.ConversationStarted;
import com.carsharing.messaging.events.MessageSent;
import lombok.RequiredArgsConstructor;
import org.springframework.context.event.EventListener;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Listens to Messaging's own events, after their transaction committed, and pushes them to the participants' open
 * sessions. Presence changes are plain application events from the presence tracker (never stored).
 */
@Component
@RequiredArgsConstructor
public class MessagingRealtimeListener {

    private final IRealtimeService realtime;

    @ApplicationModuleListener
    void on(ConversationStarted event) {
        realtime.conversationStarted(event);
    }

    @ApplicationModuleListener
    void on(MessageSent event) {
        realtime.messageSent(event);
    }

    @ApplicationModuleListener
    void on(MessageReactionChanged event) {
        realtime.reactionChanged(event);
    }

    @ApplicationModuleListener
    void on(MessagePhotosChanged event) {
        realtime.photosChanged(event);
    }

    @ApplicationModuleListener
    void on(ConversationRead event) {
        realtime.conversationRead(event);
    }

    @EventListener
    void on(PresenceChanged change) {
        realtime.presenceChanged(change);
    }
}
