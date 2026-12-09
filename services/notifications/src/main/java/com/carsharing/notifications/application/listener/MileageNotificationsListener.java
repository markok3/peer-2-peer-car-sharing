package com.carsharing.notifications.application.listener;

import com.carsharing.notifications.EmailTemplate;
import com.carsharing.notifications.application.config.NotificationProperties;
import com.carsharing.notifications.application.service.INotificationService;
import com.carsharing.notifications.domain.enums.RecipientKind;
import com.carsharing.payments.events.MileageChargeDisputed;
import com.carsharing.payments.events.MileageChargeFailed;
import com.carsharing.payments.events.MileageChargeOpened;
import com.carsharing.payments.events.MileageChargePaid;
import com.carsharing.payments.events.MileageDisputeDecided;
import java.math.BigDecimal;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Emails about a trip's extra kilometres (extra mileage v1, Payments' events): to the renter what they owe, the
 * receipt, a refused automatic charge and our team's decision on a dispute; to the host the payment, the dispute and
 * the decision. One email per listener method, so each is retried on its own.
 */
@Component
@RequiredArgsConstructor
public class MileageNotificationsListener {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEE d MMM", Locale.ENGLISH);

    private final INotificationService notificationService;
    private final NotificationProperties properties;

    /** Charged at once when the renter agreed at checkout: the receipt follows instead. */
    @ApplicationModuleListener
    void notifyRenter(MileageChargeOpened event) {
        if (event.autoCharge()) {
            return;
        }
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.MILEAGE_DUE_RENTER, Map.of(
                "carName", car(event.carName()),
                "extraKm", String.valueOf(event.extraKm()),
                "includedKm", String.valueOf(event.includedKm()),
                "drivenKm", String.valueOf(event.drivenKm()),
                "feePerKm", money(event.feePerKmMinor(), event.currency()),
                "amount", money(event.amountMinor(), event.currency()),
                "disputeUntil", DAY.format(event.disputeUntil().atZone(properties.zone())),
                "bookingId", event.bookingId().toString()));
    }

    @ApplicationModuleListener
    void notifyRenter(MileageChargePaid event) {
        String amount = money(event.amountMinor(), event.currency());
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.MILEAGE_CHARGED_RENTER, Map.of(
                "carName", car(event.carName()),
                "extraKm", String.valueOf(event.extraKm()),
                "amount", amount,
                "chargeLine", event.automatic()
                        ? "As you agreed when you booked, we've charged %s to the card you booked with.".formatted(amount)
                        : "Thanks for paying the %s.".formatted(amount),
                "bookingId", event.bookingId().toString()));
    }

    @ApplicationModuleListener
    void notifyHost(MileageChargePaid event) {
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.MILEAGE_CHARGED_HOST, Map.of(
                "carName", car(event.carName()),
                "extraKm", String.valueOf(event.extraKm()),
                "amount", money(event.amountMinor(), event.currency()),
                "bookingId", event.bookingId().toString()));
    }

    @ApplicationModuleListener
    void notifyRenter(MileageChargeFailed event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.MILEAGE_CHARGE_FAILED_RENTER,
                Map.of(
                        "carName", car(event.carName()),
                        "extraKm", String.valueOf(event.extraKm()),
                        "amount", money(event.amountMinor(), event.currency()),
                        "reason", Objects.requireNonNullElse(event.reason(), "your bank refused it"),
                        "bookingId", event.bookingId().toString()));
    }

    @ApplicationModuleListener
    void notifyHost(MileageChargeDisputed event) {
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.MILEAGE_DISPUTED_HOST, Map.of(
                "carName", car(event.carName()),
                "extraKm", String.valueOf(event.extraKm()),
                "amount", money(event.amountMinor(), event.currency()),
                "bookingId", event.bookingId().toString()));
    }

    @ApplicationModuleListener
    void notifyRenter(MileageDisputeDecided event) {
        String owed = money(event.owedMinor(), event.currency());
        String refund = money(event.refundMinor(), event.currency());
        String line = switch (Objects.requireNonNullElse(event.outcome(), "")) {
            case "UPHELD" -> "We've looked at the odometer photos of your trip in the %s and the extra kilometres "
                    .formatted(car(event.carName())) + "charge of %s stands.".formatted(owed);
            case "CANCELLED" -> "We've looked at the odometer photos of your trip in the %s and cancelled the extra "
                    .formatted(car(event.carName())) + (event.refundMinor() > 0
                    ? "kilometres charge. We're refunding %s to your card.".formatted(refund)
                    : "kilometres charge. You don't owe anything.");
            default -> "We've looked at the odometer photos of your trip in the %s and reduced the extra kilometres "
                    .formatted(car(event.carName())) + (event.refundMinor() > 0
                    ? "charge to %s. We're refunding %s to your card.".formatted(owed, refund)
                    : "charge to %s. Please pay it on your trip's page.".formatted(owed));
        };
        notificationService.notify(RecipientKind.RENTER, event.renterId(),
                EmailTemplate.MILEAGE_DISPUTE_DECIDED_RENTER, Map.of(
                        "carName", car(event.carName()),
                        "outcomeLine", line,
                        "noteLine", note(event.note()),
                        "bookingId", event.bookingId().toString()));
    }

    @ApplicationModuleListener
    void notifyHost(MileageDisputeDecided event) {
        String owed = money(event.owedMinor(), event.currency());
        String line = switch (Objects.requireNonNullElse(event.outcome(), "")) {
            case "UPHELD" -> "The extra kilometres charge of %s for the trip in your %s stands; it stays in your earnings."
                    .formatted(owed, car(event.carName()));
            case "CANCELLED" -> event.refundMinor() > 0
                    ? "We've cancelled the extra kilometres charge for the trip in your %s, so it's taken out of your earnings."
                            .formatted(car(event.carName()))
                    : "We've cancelled the extra kilometres charge for the trip in your %s. It wasn't paid yet, so your earnings don't change."
                            .formatted(car(event.carName()));
            default -> event.refundMinor() > 0
                    ? "We've reduced the extra kilometres charge for the trip in your %s to %s; your earnings change to match."
                            .formatted(car(event.carName()), owed)
                    : "We've reduced the extra kilometres charge for the trip in your %s to %s; you earn it once the renter pays."
                            .formatted(car(event.carName()), owed);
        };
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.MILEAGE_DISPUTE_DECIDED_HOST,
                Map.of(
                        "carName", car(event.carName()),
                        "outcomeLine", line,
                        "noteLine", note(event.note()),
                        "bookingId", event.bookingId().toString()));
    }

    private static String note(String note) {
        return Objects.isNull(note) || note.isBlank() ? "" : "Our team's note: " + note;
    }

    private static String money(long amountMinor, String currency) {
        return BigDecimal.valueOf(amountMinor, 2).toPlainString() + " " + Objects.requireNonNullElse(currency, "");
    }

    private static String car(String carName) {
        return Objects.requireNonNullElse(carName, "car");
    }
}
