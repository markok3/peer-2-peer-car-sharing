package com.carsharing.messaging.infrastructure.metrics;

import com.carsharing.messaging.events.ConversationStarted;
import com.carsharing.messaging.events.MessageSent;
import com.carsharing.shared.infrastructure.observability.BusinessMetrics;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Business metrics of Messaging (migration step 12 v6), counted from its own events just before their transaction
 * commits ({@code BEFORE_COMMIT}: not stored in the event publication registry, a rolled-back change is not counted).
 * {@code carsharing.messages{sender}}: messages renters and hosts sent; {@code carsharing.conversations{event}}:
 * conversations started.
 */
@Component
@RequiredArgsConstructor
class MessagingMetrics {

    static final String MESSAGES = "carsharing.messages";
    static final String CONVERSATIONS = "carsharing.conversations";

    private final BusinessMetrics metrics;

    @PostConstruct
    void start() {
        metrics.start(MESSAGES, "sender", "renter");
        metrics.start(MESSAGES, "sender", "host");
        metrics.start(CONVERSATIONS, "event", "started");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(MessageSent event) {
        metrics.count(MESSAGES, "sender", BusinessMetrics.tag(event.senderRole()));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(ConversationStarted event) {
        metrics.count(CONVERSATIONS, "event", "started");
    }
}
