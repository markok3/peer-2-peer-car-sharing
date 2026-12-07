package com.carsharing.booking.application.service;

import com.carsharing.booking.application.dto.BlockDatesRequest;
import com.carsharing.booking.application.dto.CalendarBlockResponse;
import com.carsharing.booking.application.dto.HostCalendarResponse;
import java.time.LocalDate;
import java.util.UUID;

/**
 * A host's view and changes of their car's calendar: the month view, blocking and unblocking days.
 * Only the car's host ({@code CarCalendar.ensureHostedBy}).
 */
public interface IHostCalendarService {

    /** @param to exclusive */
    HostCalendarResponse calendarOf(UUID actor, UUID listingId, LocalDate from, LocalDate to);

    CalendarBlockResponse block(UUID actor, UUID listingId, BlockDatesRequest request);

    void unblock(UUID actor, UUID listingId, UUID blockId);
}
