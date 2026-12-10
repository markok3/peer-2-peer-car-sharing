package com.carsharing.notifications.application.listener;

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
import com.carsharing.booking.events.PickUpReminderIssued;
import com.carsharing.booking.events.ReturnReminderIssued;
import com.carsharing.booking.events.TripStarted;
import com.carsharing.notifications.EmailTemplate;
import com.carsharing.notifications.application.config.NotificationProperties;
import com.carsharing.notifications.application.service.INotificationService;
import com.carsharing.notifications.domain.enums.RecipientKind;
import com.carsharing.shared.domain.Money;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Emails the renter and the host about their booking. Each side has its own listener method (and so its own event
 * publication), so when one email fails only that one is retried. Everything an email says comes from the event,
 * so this module keeps no copy of bookings.
 */
@Component
@RequiredArgsConstructor
public class BookingNotificationsListener {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM yyyy", Locale.ENGLISH);
    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH);

    private final INotificationService notificationService;
    private final NotificationProperties properties;

    @ApplicationModuleListener
    void notifyHost(BookingRequested event) {
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.BOOKING_REQUESTED_HOST, Map.of(
                "bookingId", event.bookingId().toString(),
                "renterFirstName", Objects.requireNonNullElse(event.renterFirstName(), "A renter"),
                "carName", car(event.carName()),
                "city", Objects.requireNonNullElse(event.city(), ""),
                "startDate", day(event.startDate()),
                "endDate", day(event.endDate()),
                "totalPrice", price(event.totalPrice()),
                "responseDeadline", moment(event.responseDeadline())));
    }

    @ApplicationModuleListener
    void notifyRenter(BookingRequested event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.BOOKING_REQUESTED_RENTER,
                Map.of(
                        "bookingId", event.bookingId().toString(),
                        "carName", car(event.carName()),
                        "city", Objects.requireNonNullElse(event.city(), ""),
                        "startDate", day(event.startDate()),
                        "endDate", day(event.endDate()),
                        "totalPrice", price(event.totalPrice()),
                        "responseDeadline", moment(event.responseDeadline())));
    }

    /** Booked instantly: the confirmation; a request the host accepted: "your request was accepted". */
    @ApplicationModuleListener
    void notifyRenter(BookingConfirmed event) {
        if ("HOST_ACCEPTED".equals(event.confirmation())) {
            notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.BOOKING_ACCEPTED_RENTER,
                    Map.of(
                            "bookingId", event.bookingId().toString(),
                            "carName", car(event.carName()),
                            "city", Objects.requireNonNullElse(event.city(), ""),
                            "startDate", day(event.startDate()),
                            "endDate", day(event.endDate()),
                            "totalPrice", price(event.totalPrice())));
            return;
        }
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.BOOKING_CONFIRMED_RENTER,
                confirmation(event));
    }

    /** The host is told about instant bookings; they accepted a request themselves. */
    @ApplicationModuleListener
    void notifyHost(BookingConfirmed event) {
        if (!"HOST_ACCEPTED".equals(event.confirmation())) {
            notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.BOOKING_CONFIRMED_HOST,
                    confirmation(event));
        }
    }

    @ApplicationModuleListener
    void notifyRenter(BookingDeclined event) {
        if ("ACCOUNT_RESTRICTED".equals(event.reason())) {
            notificationService.notify(RecipientKind.RENTER, event.renterId(),
                    EmailTemplate.BOOKING_REQUEST_ENDED_BY_SUPPORT_RENTER, requestEndedBySupport(event));
            return;
        }
        if ("DATES_TAKEN".equals(event.reason())) {
            notificationService.notify(RecipientKind.RENTER, event.renterId(),
                    EmailTemplate.BOOKING_DATES_TAKEN_RENTER, Map.of(
                            "carName", car(event.carName()),
                            "startDate", day(event.startDate()),
                            "endDate", day(event.endDate())));
            return;
        }
        String hostMessage = Objects.isNull(event.message()) ? ""
                : "\n\nThe host wrote: \"%s\"".formatted(event.message());
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.BOOKING_DECLINED_RENTER,
                Map.of(
                        "carName", car(event.carName()),
                        "startDate", day(event.startDate()),
                        "endDate", day(event.endDate()),
                        "hostMessage", hostMessage));
    }

    /** Only when our team ended the request (an account was terminated); the host declined the others themself. */
    @ApplicationModuleListener
    void notifyHost(BookingDeclined event) {
        if ("ACCOUNT_RESTRICTED".equals(event.reason())) {
            notificationService.notify(RecipientKind.HOST, event.hostId(),
                    EmailTemplate.BOOKING_REQUEST_ENDED_BY_SUPPORT_HOST, requestEndedBySupport(event));
        }
    }

    private static Map<String, String> requestEndedBySupport(BookingDeclined event) {
        return Map.of(
                "carName", car(event.carName()),
                "startDate", day(event.startDate()),
                "endDate", day(event.endDate()));
    }

    @ApplicationModuleListener
    void notifyRenter(BookingRequestExpired event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(),
                EmailTemplate.BOOKING_REQUEST_EXPIRED_RENTER, expiry(event));
    }

    @ApplicationModuleListener
    void notifyHost(BookingRequestExpired event) {
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.BOOKING_REQUEST_EXPIRED_HOST,
                expiry(event));
    }

    @ApplicationModuleListener
    void notifyRenter(BookingCancelled event) {
        if ("SUPPORT".equals(event.party())) {
            notificationService.notify(RecipientKind.RENTER, event.renterId(),
                    EmailTemplate.BOOKING_CANCELLED_BY_SUPPORT_RENTER, cancellationBySupport(event));
            return;
        }
        if ("HOST".equals(event.party())) {
            String hostMessage = Objects.isNull(event.message()) ? ""
                    : "\n\nThe host wrote: \"%s\"".formatted(event.message());
            notificationService.notify(RecipientKind.RENTER, event.renterId(),
                    EmailTemplate.BOOKING_CANCELLED_BY_HOST_RENTER, Map.of(
                            "carName", car(event.carName()),
                            "startDate", day(event.startDate()),
                            "endDate", day(event.endDate()),
                            "reason", cancellationReason(event.reason()),
                            "hostMessage", hostMessage));
            return;
        }
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.BOOKING_CANCELLED,
                cancellation(event));
    }

    @ApplicationModuleListener
    void notifyHost(BookingCancelled event) {
        if ("SUPPORT".equals(event.party())) {
            notificationService.notify(RecipientKind.HOST, event.hostId(),
                    EmailTemplate.BOOKING_CANCELLED_BY_SUPPORT_HOST, cancellationBySupport(event));
            return;
        }
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.BOOKING_CANCELLED,
                cancellation(event));
    }

    @ApplicationModuleListener
    void notifyRenter(BookingCompleted event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.BOOKING_COMPLETED,
                Map.of("bookingId", event.bookingId().toString()));
    }

    @ApplicationModuleListener
    void notifyHost(TripStarted event) {
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.TRIP_STARTED_HOST, Map.of(
                "bookingId", event.bookingId().toString(),
                "carName", car(event.carName()),
                "endDate", day(event.endDate())));
    }

    @ApplicationModuleListener
    void notifyRenter(PickUpReminderIssued event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.PICK_UP_REMINDER_RENTER,
                Map.of(
                        "bookingId", event.bookingId().toString(),
                        "carName", car(event.carName()),
                        "startDate", day(event.startDate()),
                        "cityLine", Objects.isNull(event.city()) ? "" : " in " + event.city()));
    }

    @ApplicationModuleListener
    void notifyRenter(ReturnReminderIssued event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.RETURN_REMINDER_RENTER,
                Map.of(
                        "bookingId", event.bookingId().toString(),
                        "carName", car(event.carName()),
                        "endDate", day(event.endDate())));
    }

    /** Events from before booking plan v5 carry no host: nobody to tell. */
    @ApplicationModuleListener
    void notifyHost(BookingCompleted event) {
        if (Objects.nonNull(event.hostId())) {
            notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.BOOKING_COMPLETED_HOST,
                    Map.of("bookingId", event.bookingId().toString(), "carName", car(event.carName())));
        }
    }

    @ApplicationModuleListener
    void notifyHost(EarlyReturnRequested event) {
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.EARLY_RETURN_REQUESTED_HOST,
                Map.of(
                        "bookingId", event.bookingId().toString(),
                        "renterFirstName", Objects.requireNonNullElse(event.renterFirstName(), "The renter"),
                        "carName", car(event.carName()),
                        "returnDate", day(event.returnDate()),
                        "bookedReturnDate", day(event.bookedReturnDate()),
                        "renterMessage", quoted("They wrote", event.message())));
    }

    @ApplicationModuleListener
    void notifyRenter(EarlyReturnAccepted event) {
        String refundLine = event.refund().isPositive()
                ? ("\n\nThe host gives back %s for the unused days. It goes back to the card you paid with once "
                + "you end the trip on %s.").formatted(price(event.refund()), day(event.returnDate()))
                : "";
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.EARLY_RETURN_ACCEPTED_RENTER,
                Map.of(
                        "bookingId", event.bookingId().toString(),
                        "carName", car(event.carName()),
                        "returnDate", day(event.returnDate()),
                        "refundLine", refundLine,
                        "hostMessage", quoted("The host wrote", event.message())));
    }

    @ApplicationModuleListener
    void notifyRenter(EarlyReturnDeclined event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.EARLY_RETURN_DECLINED_RENTER,
                Map.of(
                        "bookingId", event.bookingId().toString(),
                        "carName", car(event.carName()),
                        "returnDate", day(event.returnDate()),
                        "bookedReturnDate", day(event.bookedReturnDate()),
                        "hostMessage", quoted("The host wrote", event.message())));
    }

    @ApplicationModuleListener
    void notifyRenter(EarlyReturnMissed event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.EARLY_RETURN_MISSED_RENTER,
                Map.of(
                        "bookingId", event.bookingId().toString(),
                        "carName", car(event.carName()),
                        "returnDate", day(event.returnDate()),
                        "bookedReturnDate", day(event.bookedReturnDate())));
    }

    /** An optional note as its own paragraph ({@code \n\nThe host wrote: "..."}), or nothing. */
    private static String quoted(String who, String message) {
        return Objects.isNull(message) ? "" : "\n\n%s: \"%s\"".formatted(who, message);
    }

    private static Map<String, String> confirmation(BookingConfirmed event) {
        return Map.of(
                "bookingId", event.bookingId().toString(),
                "startDate", event.startDate().toString(),
                "endDate", event.endDate().toString(),
                "totalPrice", price(event.totalPrice()));
    }

    private static Map<String, String> expiry(BookingRequestExpired event) {
        return Map.of(
                "carName", car(event.carName()),
                "startDate", day(event.startDate()),
                "endDate", day(event.endDate()));
    }

    /** The reason as the renter reads it; the names are Booking's CancellationReason values. */
    private static String cancellationReason(String reason) {
        return switch (Objects.requireNonNullElse(reason, "OTHER")) {
            case "CAR_UNAVAILABLE" -> "the car isn't available on these days";
            case "CAR_NEEDS_REPAIR" -> "the car needs a repair or a service";
            case "PERSONAL_REASONS" -> "personal reasons";
            case "CAR_DELISTED" -> "the host took the car off the platform";
            default -> "the host couldn't keep the booking";
        };
    }

    /** Our team's reason and words, for both sides (support v6). */
    private static Map<String, String> cancellationBySupport(BookingCancelled event) {
        String reason = switch (Objects.requireNonNullElse(event.reason(), "OTHER")) {
            case "SAFETY_CONCERN" -> "a safety concern";
            case "LISTING_REMOVED" -> "the car was removed from the platform";
            case "ACCOUNT_RESTRICTED" -> "an account involved in the trip was restricted";
            case "CAR_UNAVAILABLE" -> "the car isn't available on these days";
            case "CAR_NEEDS_REPAIR" -> "the car needs a repair or a service";
            default -> "the trip couldn't go ahead";
        };
        return Map.of(
                "carName", car(event.carName()),
                "startDate", day(event.startDate()),
                "endDate", day(event.endDate()),
                "reason", reason,
                "supportMessage", Objects.isNull(event.message()) ? ""
                        : "\n\nOur team wrote: \"%s\"".formatted(event.message()));
    }

    private static Map<String, String> cancellation(BookingCancelled event) {
        String cancelledBy = event.cancelledBy().equals(event.renterId()) ? "the renter"
                : event.cancelledBy().equals(event.hostId()) ? "the host" : "our team";
        return Map.of(
                "bookingId", event.bookingId().toString(),
                "startDate", event.startDate().toString(),
                "endDate", event.endDate().toString(),
                "cancelledBy", cancelledBy);
    }

    private static String car(String carName) {
        return Objects.requireNonNullElse(carName, "car");
    }

    private static String day(LocalDate date) {
        return DAY.format(date);
    }

    private String moment(Instant instant) {
        return MOMENT.format(instant.atZone(properties.zone()));
    }

    private static String price(Money money) {
        return money.amount().toPlainString() + " " + money.currency();
    }
}
