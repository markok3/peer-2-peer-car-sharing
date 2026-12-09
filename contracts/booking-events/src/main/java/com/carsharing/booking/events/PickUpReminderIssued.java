package com.carsharing.booking.events;

import com.carsharing.shared.domain.DomainEvent;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.springframework.modulith.events.Externalized;

/**
 * The pick-up day of a confirmed booking is tomorrow: the renter and the host are reminded once. Issued from
 * {@code app.booking.trip-reminder-hour} the day before (local time in {@code app.booking.zone}). {@code carName} and
 * {@code city} are {@code null} on bookings from before booking plan v5.
 */
@Externalized("carsharing.booking.bookings::#{bookingId()}")
public record PickUpReminderIssued(UUID eventId, Instant occurredAt, UUID bookingId, UUID listingId, UUID renterId,
        UUID hostId, LocalDate startDate, LocalDate endDate, String carName, String city) implements DomainEvent {

    public static PickUpReminderIssued of(UUID bookingId, UUID listingId, UUID renterId, UUID hostId, LocalDate startDate,
            LocalDate endDate, String carName, String city) {
        return new PickUpReminderIssued(UUID.randomUUID(), Instant.now(), bookingId, listingId, renterId, hostId,
                startDate, endDate, carName, city);
    }
}
