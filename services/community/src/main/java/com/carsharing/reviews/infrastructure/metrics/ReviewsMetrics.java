package com.carsharing.reviews.infrastructure.metrics;

import com.carsharing.reviews.events.CarReviewRemoved;
import com.carsharing.reviews.events.CarReviewSubmitted;
import com.carsharing.reviews.events.RenterReviewRemoved;
import com.carsharing.reviews.events.RenterReviewSubmitted;
import com.carsharing.reviews.events.TripReviewsPublished;
import com.carsharing.shared.infrastructure.observability.BusinessMetrics;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

/**
 * Business metrics of Reviews (migration step 12 v6), counted from its own events just before their transaction
 * commits ({@code BEFORE_COMMIT}: not stored in the event publication registry, a rolled-back change is not counted).
 * {@code carsharing.reviews{event, side}}: reviews submitted (car: by the renter, renter: by the host), removed by
 * staff, and trips whose reviews were published.
 */
@Component
@RequiredArgsConstructor
class ReviewsMetrics {

    static final String REVIEWS = "carsharing.reviews";

    private final BusinessMetrics metrics;

    @PostConstruct
    void start() {
        List.of("car", "renter").forEach(side -> {
            metrics.start(REVIEWS, "event", "submitted", "side", side);
            metrics.start(REVIEWS, "event", "removed", "side", side);
        });
        metrics.start(REVIEWS, "event", "published", "side", BusinessMetrics.NONE);
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(CarReviewSubmitted event) {
        metrics.count(REVIEWS, "event", "submitted", "side", "car");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(RenterReviewSubmitted event) {
        metrics.count(REVIEWS, "event", "submitted", "side", "renter");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(CarReviewRemoved event) {
        metrics.count(REVIEWS, "event", "removed", "side", "car");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(RenterReviewRemoved event) {
        metrics.count(REVIEWS, "event", "removed", "side", "renter");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(TripReviewsPublished event) {
        metrics.count(REVIEWS, "event", "published", "side", BusinessMetrics.NONE);
    }
}
