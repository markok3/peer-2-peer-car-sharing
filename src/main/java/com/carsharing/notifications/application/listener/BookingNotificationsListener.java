package com.carsharing.notifications.application.listener;

import com.carsharing.booking.events.BookingCancelled;
import com.carsharing.booking.events.BookingCompleted;
import com.carsharing.booking.events.BookingConfirmed;
import com.carsharing.notifications.EmailTemplate;
import com.carsharing.notifications.application.service.INotificationService;
import com.carsharing.notifications.domain.enums.RecipientKind;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Emails the renter and the host about their booking. Each side has its own listener method (and so its own event
 * publication), so when one email fails only that one is retried.
 */
@Component
@RequiredArgsConstructor
public class BookingNotificationsListener {

    private final INotificationService notificationService;

    @ApplicationModuleListener
    void notifyRenter(BookingConfirmed event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.BOOKING_CONFIRMED_RENTER,
                confirmation(event));
    }

    @ApplicationModuleListener
    void notifyHost(BookingConfirmed event) {
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.BOOKING_CONFIRMED_HOST,
                confirmation(event));
    }

    @ApplicationModuleListener
    void notifyRenter(BookingCancelled event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.BOOKING_CANCELLED,
                cancellation(event));
    }

    @ApplicationModuleListener
    void notifyHost(BookingCancelled event) {
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.BOOKING_CANCELLED,
                cancellation(event));
    }

    @ApplicationModuleListener
    void notifyRenter(BookingCompleted event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.BOOKING_COMPLETED,
                Map.of("bookingId", event.bookingId().toString()));
    }

    private static Map<String, String> confirmation(BookingConfirmed event) {
        return Map.of(
                "bookingId", event.bookingId().toString(),
                "startDate", event.startDate().toString(),
                "endDate", event.endDate().toString(),
                "totalPrice", event.totalPrice().amount().toPlainString() + " " + event.totalPrice().currency());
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
}
