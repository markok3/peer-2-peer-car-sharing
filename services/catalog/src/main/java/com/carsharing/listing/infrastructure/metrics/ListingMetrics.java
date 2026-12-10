package com.carsharing.listing.infrastructure.metrics;

import com.carsharing.listing.events.CarListed;
import com.carsharing.listing.events.ListingDelisted;
import com.carsharing.listing.events.ListingPaused;
import com.carsharing.listing.events.ListingRemoved;
import com.carsharing.listing.events.ListingRestored;
import com.carsharing.shared.infrastructure.observability.BusinessMetrics;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

/**
 * Business metrics of Listing (migration step 12 v6), counted from its own events just before their transaction
 * commits ({@code BEFORE_COMMIT}: not stored in the event publication registry, a rolled-back change is not counted).
 * {@code carsharing.listings{event}}: cars listed (also relisted or resumed), paused, delisted, removed and restored
 * by staff.
 */
@Component
@RequiredArgsConstructor
class ListingMetrics {

    static final String LISTINGS = "carsharing.listings";

    private final BusinessMetrics metrics;

    @PostConstruct
    void start() {
        List.of("listed", "paused", "delisted", "removed", "restored").forEach(event -> metrics.start(LISTINGS, "event", event));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(CarListed event) {
        metrics.count(LISTINGS, "event", "listed");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(ListingPaused event) {
        metrics.count(LISTINGS, "event", "paused");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(ListingDelisted event) {
        metrics.count(LISTINGS, "event", "delisted");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(ListingRemoved event) {
        metrics.count(LISTINGS, "event", "removed");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(ListingRestored event) {
        metrics.count(LISTINGS, "event", "restored");
    }
}
