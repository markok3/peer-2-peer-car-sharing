package com.carsharing.messaging.domain.model;

import com.carsharing.messaging.domain.enums.TripStatus;
import com.carsharing.shared.domain.Guard;
import java.util.Optional;
import java.util.UUID;

/**
 * Messaging's local copy of a booking between the two participants (the chat header shows it), kept from
 * Booking's events. Stored in the conversation's JSONB {@code trips}; dates are ISO days ({@code yyyy-MM-dd}).
 *
 * @param carName   {@code null} on bookings before booking plan v5
 * @param startDate the pick-up day; {@code null} if never seen
 * @param endDate   the return day; {@code null} if never seen
 */
public record TripReference(UUID bookingId, String carName, String startDate, String endDate, TripStatus status) {

    public TripReference {
        Guard.notNull(bookingId, "bookingId");
        Guard.notNull(status, "status");
    }

    public boolean isFor(UUID booking) {
        return bookingId.equals(booking);
    }

    /** The known trip with the newer status; values the newer news does not carry are kept. */
    public static TripReference merge(TripReference known, TripReference news) {
        return new TripReference(known.bookingId(),
                Optional.ofNullable(news.carName()).orElse(known.carName()),
                Optional.ofNullable(news.startDate()).orElse(known.startDate()),
                Optional.ofNullable(news.endDate()).orElse(known.endDate()),
                news.status());
    }
}
