package com.carsharing.shared.infrastructure.messaging;

/**
 * Kafka record headers every externalized event carries, part of the published contract next to the JSON body: a
 * consumer reads {@link #EVENT_TYPE} to pick the record type and {@link #EVENT_ID} to drop a record it has seen
 * already, without parsing the body.
 */
public final class EventHeaders {

    /** The event record's simple name, for example {@code BookingConfirmed}. */
    public static final String EVENT_TYPE = "event-type";

    /** The event's {@code eventId} (a UUID), the same in every delivery of the event. */
    public static final String EVENT_ID = "event-id";

    private EventHeaders() {
    }
}
