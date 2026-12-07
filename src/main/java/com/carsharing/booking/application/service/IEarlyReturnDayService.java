package com.carsharing.booking.application.service;

import com.carsharing.booking.domain.model.BookingId;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

/**
 * Closes early returns whose day has passed, for {@code EarlyReturnDayJob}: an unanswered request lapses, an accepted
 * one whose car was not brought back is missed (no refund, the booked return day stands). Each booking in its own
 * transaction; idempotent.
 */
public interface IEarlyReturnDayService {

    /** Trips under way with an open or accepted early return whose day is before {@code today}. */
    List<BookingId> passedDays(LocalDate today);

    void dayPassed(BookingId id, LocalDate today, Instant now);
}
