package com.carsharing.notifications.application.listener;

import com.carsharing.notifications.EmailTemplate;
import com.carsharing.notifications.application.config.NotificationProperties;
import com.carsharing.notifications.application.service.INotificationService;
import com.carsharing.notifications.domain.enums.RecipientKind;
import com.carsharing.payments.events.SecurityDepositApplied;
import com.carsharing.payments.events.SecurityDepositHeld;
import com.carsharing.payments.events.SecurityDepositKeptForClaim;
import com.carsharing.payments.events.SecurityDepositReleased;
import com.carsharing.payments.events.SecurityDepositRenewalFailed;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Emails the renter about their security deposit (security deposit v1, Payments' events): the hold, a renewal that
 * failed, the release, the hold kept for a damage claim and the deposit paying it. One email per listener method, so
 * each is retried on its own.
 */
@Component
@RequiredArgsConstructor
public class SecurityDepositNotificationsListener {

    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH);
    private static final String RELEASE_AFTER = "24 hours";

    private final INotificationService notificationService;
    private final NotificationProperties properties;

    @ApplicationModuleListener
    void notifyRenter(SecurityDepositHeld event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.DEPOSIT_HELD_RENTER, Map.of(
                "carName", car(event.carName()),
                "amount", money(event.amountMinor(), event.currency()),
                "cardLast4", Objects.requireNonNullElse(event.cardLast4(), "...."),
                "releaseAfter", RELEASE_AFTER,
                "bookingId", event.bookingId().toString()));
    }

    @ApplicationModuleListener
    void notifyRenter(SecurityDepositRenewalFailed event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.DEPOSIT_RENEWAL_FAILED_RENTER,
                Map.of(
                        "carName", car(event.carName()),
                        "amount", money(event.amountMinor(), event.currency()),
                        "reason", Objects.requireNonNullElse(event.reason(), "your bank refused the hold."),
                        "holdUntil", Objects.isNull(event.holdUntil()) ? "it runs out" : moment(event.holdUntil()),
                        "bookingId", event.bookingId().toString()));
    }

    @ApplicationModuleListener
    void notifyRenter(SecurityDepositReleased event) {
        String amount = money(event.amountMinor(), event.currency());
        String line = event.refundMinor() > 0
                ? "The damage claim about your trip in the %s is closed, so we're sending the %s we took from your deposit back to your card."
                        .formatted(car(event.carName()), money(event.refundMinor(), event.currency()))
                : switch (Objects.requireNonNullElse(event.reason(), "")) {
                    case "BOOKING_CANCELLED" -> "Your booking of the %s was cancelled, so we've released the %s hold on your card."
                            .formatted(car(event.carName()), amount);
                    case "CLAIM_CLOSED" -> "The damage claim about your trip in the %s is closed, so we've released the %s hold on your card."
                            .formatted(car(event.carName()), amount);
                    default -> "No damage was reported after your trip in the %s, so we've released the %s hold on your card."
                            .formatted(car(event.carName()), amount);
                };
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.DEPOSIT_RELEASED_RENTER,
                Map.of(
                        "carName", car(event.carName()),
                        "releaseLine", line,
                        "bookingId", event.bookingId().toString()));
    }

    @ApplicationModuleListener
    void notifyRenter(SecurityDepositKeptForClaim event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.DEPOSIT_KEPT_FOR_CLAIM_RENTER,
                Map.of(
                        "carName", car(event.carName()),
                        "amount", money(event.amountMinor(), event.currency()),
                        "claimId", event.claimId().toString()));
    }

    @ApplicationModuleListener
    void notifyRenter(SecurityDepositApplied event) {
        long rest = event.claimOwedMinor() - event.appliedMinor();
        String remainder = rest > 0
                ? "The claim is %s more than your deposit. Please pay the rest in your Resolution centre."
                        .formatted(money(rest, event.currency()))
                : "The claim is paid in full. Anything left of your deposit goes back to your card.";
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.DEPOSIT_APPLIED_RENTER,
                Map.of(
                        "carName", car(event.carName()),
                        "appliedLine", "We've used %s of your security deposit to pay the damage claim about your trip in the %s."
                                .formatted(money(event.appliedMinor(), event.currency()), car(event.carName())),
                        "remainderLine", remainder));
    }

    private static String money(long amountMinor, String currency) {
        return BigDecimal.valueOf(amountMinor, 2).toPlainString() + " " + Objects.requireNonNullElse(currency, "");
    }

    private static String car(String carName) {
        return Objects.requireNonNullElse(carName, "car");
    }

    private String moment(Instant instant) {
        return MOMENT.format(instant.atZone(properties.zone()));
    }
}
