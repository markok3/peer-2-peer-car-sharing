package com.carsharing.messaging.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** Messaging's typed id of a Message, stored in a single UUID column. */
@Embeddable
public record MessageId(UUID value) implements Serializable {

    public MessageId {
        Guard.notNull(value, "MessageId");
    }

    public static MessageId newId() {
        return new MessageId(UUID.randomUUID());
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
