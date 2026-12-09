package com.carsharing.messaging.application.listener;

import com.carsharing.booking.events.BookingCancelled;
import com.carsharing.booking.events.BookingCompleted;
import com.carsharing.booking.events.BookingConfirmed;
import com.carsharing.booking.events.BookingDeclined;
import com.carsharing.booking.events.BookingRequestExpired;
import com.carsharing.booking.events.BookingRequested;
import com.carsharing.booking.events.EarlyReturnAccepted;
import com.carsharing.booking.events.EarlyReturnDeclined;
import com.carsharing.booking.events.EarlyReturnMissed;
import com.carsharing.booking.events.EarlyReturnRequested;
import com.carsharing.booking.events.EarlyReturnWithdrawn;
import com.carsharing.booking.events.TripEndedEarly;
import com.carsharing.booking.events.TripStarted;
import com.carsharing.messaging.application.dto.BookingNews;
import com.carsharing.messaging.application.service.IBookingNewsService;
import com.carsharing.messaging.domain.enums.NoticeKind;
import com.carsharing.messaging.domain.enums.TripStatus;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Reacts to Booking's events: a request or a confirmed booking opens the renter and host's conversation, and every
 * step of the booking posts a system notice there. Translates Booking's events into Messaging's own
 * {@link BookingNews}. Events from before booking plan v5 carry no host id and are skipped.
 */
@Component
@RequiredArgsConstructor
public class BookingNewsListener {

    private final IBookingNewsService bookingNews;

    @ApplicationModuleListener
    void on(BookingRequested event) {
        bookingNews.record(new BookingNews(event.eventId(), event.bookingId(), event.renterId(), event.hostId(),
                NoticeKind.BOOKING_REQUESTED, TripStatus.REQUESTED, event.carName(), event.startDate(),
                event.endDate(), event.renterFirstName(), null));
    }

    @ApplicationModuleListener
    void on(BookingConfirmed event) {
        bookingNews.record(new BookingNews(event.eventId(), event.bookingId(), event.renterId(), event.hostId(),
                NoticeKind.BOOKING_CONFIRMED, TripStatus.CONFIRMED, event.carName(), event.startDate(),
                event.endDate(), null, null));
    }

    @ApplicationModuleListener
    void on(BookingDeclined event) {
        bookingNews.record(new BookingNews(event.eventId(), event.bookingId(), event.renterId(), event.hostId(),
                NoticeKind.BOOKING_DECLINED, TripStatus.DECLINED, event.carName(), event.startDate(),
                event.endDate(), null, event.reason()));
    }

    @ApplicationModuleListener
    void on(BookingRequestExpired event) {
        bookingNews.record(new BookingNews(event.eventId(), event.bookingId(), event.renterId(), event.hostId(),
                NoticeKind.BOOKING_REQUEST_EXPIRED, TripStatus.EXPIRED, event.carName(), event.startDate(),
                event.endDate(), null, null));
    }

    @ApplicationModuleListener
    void on(BookingCancelled event) {
        bookingNews.record(new BookingNews(event.eventId(), event.bookingId(), event.renterId(), event.hostId(),
                NoticeKind.BOOKING_CANCELLED, TripStatus.CANCELLED, event.carName(), event.startDate(),
                event.endDate(), null, event.party()));
    }

    @ApplicationModuleListener
    void on(TripStarted event) {
        bookingNews.record(new BookingNews(event.eventId(), event.bookingId(), event.renterId(), event.hostId(),
                NoticeKind.TRIP_STARTED, TripStatus.IN_PROGRESS, event.carName(), event.startDate(),
                event.endDate(), null, null));
    }

    @ApplicationModuleListener
    void on(BookingCompleted event) {
        if (Objects.isNull(event.hostId())) {
            return;
        }
        bookingNews.record(new BookingNews(event.eventId(), event.bookingId(), event.renterId(), event.hostId(),
                NoticeKind.TRIP_COMPLETED, TripStatus.COMPLETED, event.carName(), null, null, null, null));
    }

    @ApplicationModuleListener
    void on(EarlyReturnRequested event) {
        bookingNews.record(new BookingNews(event.eventId(), event.bookingId(), event.renterId(), event.hostId(),
                NoticeKind.EARLY_RETURN_REQUESTED, TripStatus.IN_PROGRESS, event.carName(), null, null, null,
                event.returnDate().toString()));
    }

    /** The trip keeps its dates until the car is back on the agreed day. */
    @ApplicationModuleListener
    void on(EarlyReturnAccepted event) {
        bookingNews.record(new BookingNews(event.eventId(), event.bookingId(), event.renterId(), event.hostId(),
                NoticeKind.EARLY_RETURN_ACCEPTED, TripStatus.IN_PROGRESS, event.carName(), null, null, null,
                event.returnDate().toString()));
    }

    /** The trip's copy takes the new return day; the detail is the refund ("45.00 EUR"), if any. */
    @ApplicationModuleListener
    void on(TripEndedEarly event) {
        String refund = event.refund().isPositive()
                ? "%s %s".formatted(event.refund().amount().toPlainString(), event.refund().currency())
                : null;
        bookingNews.record(new BookingNews(event.eventId(), event.bookingId(), event.renterId(), event.hostId(),
                NoticeKind.EARLY_RETURN_COMPLETED, TripStatus.COMPLETED, event.carName(), event.startDate(),
                event.returnDate(), null, refund));
    }

    @ApplicationModuleListener
    void on(EarlyReturnMissed event) {
        bookingNews.record(new BookingNews(event.eventId(), event.bookingId(), event.renterId(), event.hostId(),
                NoticeKind.EARLY_RETURN_MISSED, TripStatus.IN_PROGRESS, event.carName(), null, null, null,
                event.returnDate().toString()));
    }

    @ApplicationModuleListener
    void on(EarlyReturnDeclined event) {
        bookingNews.record(new BookingNews(event.eventId(), event.bookingId(), event.renterId(), event.hostId(),
                NoticeKind.EARLY_RETURN_DECLINED, TripStatus.IN_PROGRESS, event.carName(), event.startDate(),
                event.bookedReturnDate(), null, event.returnDate().toString()));
    }

    @ApplicationModuleListener
    void on(EarlyReturnWithdrawn event) {
        bookingNews.record(new BookingNews(event.eventId(), event.bookingId(), event.renterId(), event.hostId(),
                NoticeKind.EARLY_RETURN_WITHDRAWN, TripStatus.IN_PROGRESS, event.carName(), null, null, null,
                event.returnDate().toString()));
    }
}
