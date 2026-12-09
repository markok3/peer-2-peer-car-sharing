package com.carsharing.support.application.listener;

import com.carsharing.balances.events.PayoutFailed;
import com.carsharing.payments.events.MileageChargeDisputed;
import com.carsharing.payments.events.MileageChargeRefundFailed;
import com.carsharing.payments.events.TripPaymentDisputed;
import com.carsharing.payments.events.TripPaymentRefundFailed;
import com.carsharing.support.application.service.IInternalCaseService;
import com.carsharing.support.domain.enums.CaseTopic;
import com.carsharing.support.domain.enums.RequesterKind;
import java.util.Locale;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Money that went wrong in Payments and Balances needs a person: each of these events opens a staff-only case about
 * the account concerned (idempotent by the event's id). Support only records it; the fix happens with the owning
 * module.
 */
@Component("supportMoneyEventsListener")
@RequiredArgsConstructor
public class MoneyEventsListener {

    private final IInternalCaseService internalCases;

    @ApplicationModuleListener
    void on(TripPaymentRefundFailed event) {
        internalCases.openForEvent(event.eventId(), RequesterKind.RENTER, event.renterId(), CaseTopic.PAYMENTS,
                "Refund failed: %s".formatted(money(event.amountMinor(), event.currency())), event.bookingId(),
                ("The bank refused to refund %s to the renter's card (reason: %s). The renter is still owed this "
                        + "money. Trip payment %s, refund %s.").formatted(money(event.amountMinor(), event.currency()),
                        reason(event.reason()), event.tripPaymentId(), event.refundId()));
    }

    @ApplicationModuleListener
    void on(TripPaymentDisputed event) {
        internalCases.openForEvent(event.eventId(), RequesterKind.HOST, event.hostId(), CaseTopic.PAYMENTS,
                "Bank dispute on a trip: %s".formatted(money(event.amountMinor(), event.currency())), event.bookingId(),
                ("The renter's bank disputes %s of a charged trip (reason: %s). The host's payouts are paused until "
                        + "the bank decides. Send evidence in the payment provider's dashboard. Trip payment %s, "
                        + "renter %s, dispute %s.").formatted(money(event.amountMinor(), event.currency()),
                        reason(event.reason()), event.tripPaymentId(), event.renterId(), event.disputeId()));
    }

    /** Extra mileage v1: the renter disputes what a trip's extra kilometres cost; our team decides. */
    @ApplicationModuleListener
    void on(MileageChargeDisputed event) {
        internalCases.openForEvent(event.eventId(), RequesterKind.RENTER, event.renterId(), CaseTopic.PAYMENTS,
                "Extra mileage disputed: %s".formatted(money(event.amountMinor(), event.currency())), event.bookingId(),
                ("The renter disputes the extra mileage charge of %s for %s (%s). Odometer at pick-up %d km, at "
                        + "return %d km: %d km driven, %d km included, %d km extra. The renter says: \"%s\". "
                        + "Compare the check-in and check-out photos, then decide on the trip's page in the staff "
                        + "console (the amount the renter owes, 0 to the full charge); any refund goes back to the "
                        + "renter's card. Host %s.").formatted(money(event.amountMinor(), event.currency()),
                        Objects.requireNonNullElse(event.carName(), "the car"),
                        event.paid() ? "already paid" : "not paid yet", event.pickUpOdometerKm(),
                        event.returnOdometerKm(), event.drivenKm(), event.includedKm(), event.extraKm(),
                        event.reason(), event.hostId()));
    }

    /** Extra mileage v1: a decided mileage refund didn't reach the renter's card. */
    @ApplicationModuleListener
    void on(MileageChargeRefundFailed event) {
        internalCases.openForEvent(event.eventId(), RequesterKind.RENTER, event.renterId(), CaseTopic.PAYMENTS,
                "Mileage refund failed: %s".formatted(money(event.amountMinor(), event.currency())), event.bookingId(),
                ("The bank refused to refund %s of an extra mileage charge to the renter's card (reason: %s). The "
                        + "renter is still owed this money.").formatted(money(event.amountMinor(), event.currency()),
                        reason(event.reason())));
    }

    @ApplicationModuleListener
    void on(PayoutFailed event) {
        internalCases.openForEvent(event.eventId(), RequesterKind.HOST, event.hostId(), CaseTopic.PAYOUTS,
                "Payout failed: %s".formatted(money(event.amountMinor(), event.currency())), event.bookingId(),
                ("A payout of %s to the host failed %d times and is not tried again (reason: %s). Check the host's "
                        + "payout account with them. Payout %s.").formatted(money(event.amountMinor(),
                        event.currency()), event.attempts(), reason(event.reason()), event.payoutId()));
    }

    private static String money(long amountMinor, String currency) {
        return String.format(Locale.ROOT, "%d.%02d %s", amountMinor / 100, Math.abs(amountMinor % 100),
                Objects.requireNonNullElse(currency, "").toUpperCase(Locale.ROOT));
    }

    private static String reason(String reason) {
        return Objects.isNull(reason) || reason.isBlank() ? "not given" : reason;
    }
}
