package com.carsharing.shared.infrastructure.messaging.inbound;

/**
 * A Kafka record of a known event type that cannot be turned into its event: no {@code event-id}, or a body that does
 * not match the record. Retrying will not help, so after {@code app.events.inbound.read-attempts} it goes to the dead
 * letter topic.
 */
public class UnreadableEventException extends RuntimeException {

    public UnreadableEventException(String message, Throwable cause) {
        super(message, cause);
    }
}
