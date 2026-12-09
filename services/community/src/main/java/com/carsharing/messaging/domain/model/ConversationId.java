package com.carsharing.messaging.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** Messaging's typed id of a Conversation, stored in a single UUID column. */
@Embeddable
public record ConversationId(UUID value) implements Serializable {

    public ConversationId {
        Guard.notNull(value, "ConversationId");
    }

    public static ConversationId newId() {
        return new ConversationId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
