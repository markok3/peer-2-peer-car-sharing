package com.carsharing.notifications.application.listener;

import com.carsharing.notifications.EmailTemplate;
import com.carsharing.notifications.application.config.NotificationProperties;
import com.carsharing.notifications.application.service.INotificationService;
import com.carsharing.notifications.domain.enums.RecipientKind;
import com.carsharing.payments.events.ClaimAutoChargeFailed;
import com.carsharing.payments.events.ClaimChargeCoveredByPlatform;
import com.carsharing.payments.events.ClaimChargeOverdue;
import com.carsharing.payments.events.ClaimChargePaid;
import com.carsharing.payments.events.ClaimChargeReminderIssued;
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
 * Emails about collecting an unpaid damage claim (claims v3, Payments' events): the renter is reminded, told when the
 * claim is overdue, when an automatic charge failed or went through; the host when our protection fund paid them.
 * One email per listener method, so each is retried on its own.
 */
@Component
@RequiredArgsConstructor
public class ClaimCollectionNotificationsListener {

    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH);
    private static final String RESOLUTION_CENTRE = "/resolution-centre";
    private static final String HOST_CLAIM_PATH = "/host/claims/";

    private final INotificationService notificationService;
    private final NotificationProperties properties;

    @ApplicationModuleListener
    void notifyRenter(ClaimChargeReminderIssued event) {
        String autoCharge = Objects.isNull(event.autoChargeCardLast4())
                ? "If it isn't paid by then, our team will follow up."
                : "If it isn't paid by then, we'll charge your card ending in %s, as you agreed when you booked."
                        .formatted(event.autoChargeCardLast4());
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.CLAIM_PAYMENT_REMINDER_RENTER,
                Map.of(
                        "carName", car(event.carName()),
                        "amount", money(event.amountMinor(), event.currency()),
                        "payBy", moment(event.payBy()),
                        "autoChargeLine", autoCharge,
                        "paymentPath", RESOLUTION_CENTRE));
    }

    @ApplicationModuleListener
    void notifyRenter(ClaimChargeOverdue event) {
        String autoCharge = event.autoCharge()
                ? "As you agreed when you booked, we'll now charge the card you paid for the trip with."
                : "Please pay it yourself in your Resolution centre.";
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.CLAIM_PAYMENT_OVERDUE_RENTER,
                Map.of(
                        "carName", car(event.carName()),
                        "amount", money(event.amountMinor(), event.currency()),
                        "autoChargeLine", autoCharge,
                        "paymentPath", RESOLUTION_CENTRE));
    }

    @ApplicationModuleListener
    void notifyRenter(ClaimAutoChargeFailed event) {
        String nextTry = Objects.isNull(event.nextTryAt())
                ? "We won't try your card again."
                : "We'll try your card again on " + moment(event.nextTryAt()) + ".";
        notificationService.notify(RecipientKind.RENTER, event.renterId(),
                EmailTemplate.CLAIM_AUTO_CHARGE_FAILED_RENTER, Map.of(
                        "carName", car(event.carName()),
                        "amount", money(event.amountMinor(), event.currency()),
                        "reason", Objects.requireNonNullElse(event.reason(), "the payment was refused."),
                        "nextTryLine", nextTry,
                        "paymentPath", RESOLUTION_CENTRE));
    }

    @ApplicationModuleListener
    void notifyRenter(ClaimChargePaid event) {
        if (!event.automatic()) {
            return;
        }
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.CLAIM_AUTO_CHARGED_RENTER,
                Map.of(
                        "carName", car(event.carName()),
                        "amount", money(event.amountMinor(), event.currency()),
                        "paymentPath", RESOLUTION_CENTRE));
    }

    @ApplicationModuleListener
    void notifyHost(ClaimChargeCoveredByPlatform event) {
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.CLAIM_COVERED_HOST, Map.of(
                "carName", car(event.carName()),
                "amount", money(event.amountMinor(), event.currency()),
                "claimPath", HOST_CLAIM_PATH + event.claimId()));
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
