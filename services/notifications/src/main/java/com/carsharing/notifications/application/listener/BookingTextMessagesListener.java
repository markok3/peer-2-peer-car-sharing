package com.carsharing.notifications.application.listener;

import com.carsharing.booking.events.BookingCancelled;
import com.carsharing.booking.events.BookingConfirmed;
import com.carsharing.booking.events.BookingRequested;
import com.carsharing.booking.events.PickUpReminderIssued;
import com.carsharing.booking.events.ReturnReminderIssued;
import com.carsharing.notifications.application.config.NotificationProperties;
import com.carsharing.notifications.application.enums.SmsTemplate;
import com.carsharing.notifications.application.service.INotificationService;
import com.carsharing.notifications.domain.enums.RecipientKind;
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
 * Texts hosts about what needs them soon: a new request (answer before it expires), an instant booking, a renter's
 * cancellation, and tomorrow's pick-ups and returns. Only to a verified mobile number with trip texts on (Settings →
 * Notifications); renters have no mobile number yet and get emails only. One text per listener method, so each is
 * its own event publication and only a failed text is retried. The emails are sent by
 * {@link BookingNotificationsListener}.
 */
@Component
@RequiredArgsConstructor
public class BookingTextMessagesListener {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);
    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("d MMM HH:mm", Locale.ENGLISH);

    private final INotificationService notificationService;
    private final NotificationProperties properties;

    @ApplicationModuleListener
    void textHost(BookingRequested event) {
        notificationService.text(RecipientKind.HOST, event.hostId(), SmsTemplate.BOOKING_REQUESTED_HOST, Map.of(
                "bookingId", event.bookingId().toString(),
                "renterFirstName", Objects.requireNonNullElse(event.renterFirstName(), "A renter"),
                "carName", car(event.carName()),
                "startDate", day(event.startDate()),
                "endDate", day(event.endDate()),
                "responseDeadline", moment(event.responseDeadline())));
    }

    /** Only instant bookings: a host who accepted a request knows already. */
    @ApplicationModuleListener
    void textHost(BookingConfirmed event) {
        if (!"HOST_ACCEPTED".equals(event.confirmation())) {
            notificationService.text(RecipientKind.HOST, event.hostId(), SmsTemplate.BOOKING_CONFIRMED_HOST, Map.of(
                    "bookingId", event.bookingId().toString(),
                    "carName", car(event.carName()),
                    "startDate", day(event.startDate()),
                    "endDate", day(event.endDate())));
        }
    }

    /** Only when the renter cancelled: a host who cancelled knows already. */
    @ApplicationModuleListener
    void textHost(BookingCancelled event) {
        if (Objects.equals(event.cancelledBy(), event.renterId())) {
            notificationService.text(RecipientKind.HOST, event.hostId(), SmsTemplate.BOOKING_CANCELLED_BY_RENTER_HOST,
                    Map.of(
                            "carName", car(event.carName()),
                            "startDate", day(event.startDate()),
                            "endDate", day(event.endDate())));
        }
    }

    @ApplicationModuleListener
    void textHost(PickUpReminderIssued event) {
        notificationService.text(RecipientKind.HOST, event.hostId(), SmsTemplate.PICK_UP_TOMORROW_HOST, Map.of(
                "bookingId", event.bookingId().toString(),
                "carName", car(event.carName())));
    }

    @ApplicationModuleListener
    void textHost(ReturnReminderIssued event) {
        notificationService.text(RecipientKind.HOST, event.hostId(), SmsTemplate.RETURN_TOMORROW_HOST, Map.of(
                "bookingId", event.bookingId().toString(),
                "carName", car(event.carName())));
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
}
