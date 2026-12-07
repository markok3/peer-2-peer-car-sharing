package com.carsharing.booking.application.service;

import com.carsharing.booking.domain.model.BookingId;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Reminds renters and hosts the day before a pick-up or a return, for {@code TripReminderJob}. Each booking is
 * changed in its own transaction (one aggregate per transaction); everything is idempotent, so a booking is reminded
 * once however often the job runs.
 */
public interface ITripReminderService {

    /** Confirmed bookings picked up tomorrow that were not reminded yet. */
    List<BookingId> pickUpsDue(LocalDate today);

    /** Trips under way that end tomorrow and were not reminded yet. */
    List<BookingId> returnsDue(LocalDate today);

    void remindOfPickUp(BookingId id, LocalDate today, Instant now);

    void remindOfReturn(BookingId id, LocalDate today, Instant now);
}
