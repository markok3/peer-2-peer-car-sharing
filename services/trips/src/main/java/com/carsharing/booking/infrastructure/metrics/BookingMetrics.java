package com.carsharing.booking.infrastructure.metrics;

import com.carsharing.booking.events.BookingCancelled;
import com.carsharing.booking.events.BookingCompleted;
import com.carsharing.booking.events.BookingConfirmed;
import com.carsharing.booking.events.BookingDeclined;
import com.carsharing.booking.events.BookingRequestExpired;
import com.carsharing.booking.events.BookingRequested;
import com.carsharing.booking.events.TripEndedEarly;
import com.carsharing.booking.events.TripStarted;
import com.carsharing.shared.domain.Money;
import com.carsharing.shared.infrastructure.observability.BusinessMetrics;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;
import java.util.Objects;

import static com.carsharing.shared.infrastructure.observability.BusinessMetrics.NONE;
import static com.carsharing.shared.infrastructure.observability.BusinessMetrics.tag;

/**
 * Business metrics of Booking (migration step 12 v6), counted from Booking's own events just before their transaction
 * commits ({@code BEFORE_COMMIT}: not stored in the event publication registry, and a rolled-back booking is not
 * counted; {@code fallbackExecution} for events published outside a transaction).
 * <ul>
 *   <li>{@code carsharing.bookings{event, detail}}: requested, confirmed ({@code detail} instant or host_accepted),
 *       declined (the reason), expired, cancelled (who: renter, host or support), started, completed, ended_early;</li>
 *   <li>{@code carsharing.bookings.value{event, currency}}: the trip price of requested and confirmed bookings;</li>
 *   <li>{@code carsharing.trips.distance{kind}}: kilometres driven and extra kilometres of completed trips.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
class BookingMetrics {

    static final String BOOKINGS = "carsharing.bookings";
    static final String VALUE = "carsharing.bookings.value";
    static final String DISTANCE = "carsharing.trips.distance";

    private final BusinessMetrics metrics;

    @PostConstruct
    void start() {
        List.of("requested", "expired", "started", "completed", "ended_early")
                .forEach(event -> metrics.start(BOOKINGS, "event", event, "detail", NONE));
        List.of("instant", "host_accepted").forEach(mode -> metrics.start(BOOKINGS, "event", "confirmed", "detail", mode));
        List.of("renter", "host", "support").forEach(party -> metrics.start(BOOKINGS, "event", "cancelled", "detail", party));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(BookingRequested event) {
        booking("requested", NONE);
        value("requested", event.totalPrice());
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(BookingConfirmed event) {
        booking("confirmed", tag(event.confirmation()));
        value("confirmed", event.totalPrice());
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(BookingDeclined event) {
        booking("declined", tag(event.reason()));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(BookingRequestExpired event) {
        booking("expired", NONE);
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(BookingCancelled event) {
        booking("cancelled", tag(event.party()));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(TripStarted event) {
        booking("started", NONE);
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(TripEndedEarly event) {
        booking("ended_early", NONE);
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(BookingCompleted event) {
        booking("completed", NONE);
        if (Objects.nonNull(event.mileage())) {
            metrics.record(DISTANCE, "km", event.mileage().drivenKm(), "kind", "driven");
            metrics.record(DISTANCE, "km", event.mileage().extraKm(), "kind", "extra");
        }
    }

    private void booking(String event, String detail) {
        metrics.count(BOOKINGS, "event", event, "detail", detail);
    }

    private void value(String event, Money price) {
        if (Objects.nonNull(price)) {
            metrics.amount(VALUE, price.amount(), price.currency(), "event", event);
        }
    }
}
