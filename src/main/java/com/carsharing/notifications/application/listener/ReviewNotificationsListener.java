package com.carsharing.notifications.application.listener;

import com.carsharing.notifications.EmailTemplate;
import com.carsharing.notifications.application.config.NotificationProperties;
import com.carsharing.notifications.application.service.INotificationService;
import com.carsharing.notifications.domain.enums.RecipientKind;
import com.carsharing.reviews.events.CarReviewSubmitted;
import com.carsharing.reviews.events.RenterReviewSubmitted;
import com.carsharing.reviews.events.TripReviewsPublished;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Emails about reviews (Reviews' events): when one side has reviewed the trip and the other hasn't, the other is
 * nudged to write theirs (reviews are double-blind, so writing is how they read it); when the reviews are published,
 * each side that was reviewed hears about it. One email per listener method, so each is retried on its own.
 */
@Component
@RequiredArgsConstructor
public class ReviewNotificationsListener {

    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH);

    private final INotificationService notificationService;
    private final NotificationProperties properties;

    @ApplicationModuleListener
    void notifyHost(CarReviewSubmitted event) {
        if (event.hostHasWritten()) {
            return; // both wrote: the reviews are published now, which has its own email
        }
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.REVIEW_WAITING_HOST, Map.of(
                "bookingId", event.bookingId().toString(),
                "renterName", Objects.requireNonNullElse(event.renterName(), "Your renter"),
                "carName", car(event.carName()),
                "closesAt", moment(event.closesAt())));
    }

    @ApplicationModuleListener
    void notifyRenter(RenterReviewSubmitted event) {
        if (event.renterHasWritten()) {
            return;
        }
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.REVIEW_WAITING_RENTER,
                Map.of(
                        "bookingId", event.bookingId().toString(),
                        "hostName", Objects.requireNonNullElse(event.hostName(), "Your host"),
                        "carName", car(event.carName()),
                        "closesAt", moment(event.closesAt())));
    }

    @ApplicationModuleListener
    void notifyHost(TripReviewsPublished event) {
        if (Objects.isNull(event.carRating())) {
            return; // the renter wrote nothing about the host's car
        }
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.REVIEWS_PUBLISHED_HOST, Map.of(
                "bookingId", event.bookingId().toString(),
                "carName", car(event.carName())));
    }

    @ApplicationModuleListener
    void notifyRenter(TripReviewsPublished event) {
        if (Objects.isNull(event.renterRating())) {
            return; // the host wrote nothing about the renter
        }
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.REVIEWS_PUBLISHED_RENTER,
                Map.of(
                        "bookingId", event.bookingId().toString(),
                        "carName", car(event.carName())));
    }

    private static String car(String carName) {
        return Objects.requireNonNullElse(carName, "car");
    }

    private String moment(Instant instant) {
        return MOMENT.format(instant.atZone(properties.zone()));
    }
}
