package com.carsharing.payments.infrastructure.metrics;

import com.carsharing.payments.events.ClaimAutoChargeFailed;
import com.carsharing.payments.events.ClaimChargeCoveredByPlatform;
import com.carsharing.payments.events.ClaimChargeEscalated;
import com.carsharing.payments.events.ClaimChargeOverdue;
import com.carsharing.payments.events.ClaimChargePaid;
import com.carsharing.payments.events.ClaimChargeReminderIssued;
import com.carsharing.payments.events.MileageChargeDisputed;
import com.carsharing.payments.events.MileageChargeFailed;
import com.carsharing.payments.events.MileageChargeOpened;
import com.carsharing.payments.events.MileageChargePaid;
import com.carsharing.payments.events.MileageChargeRefundFailed;
import com.carsharing.payments.events.MileageChargeRefunded;
import com.carsharing.payments.events.MileageDisputeDecided;
import com.carsharing.payments.events.PaymentMethodAdded;
import com.carsharing.payments.events.PaymentMethodRemoved;
import com.carsharing.payments.events.SecurityDepositApplied;
import com.carsharing.payments.events.SecurityDepositCaptured;
import com.carsharing.payments.events.SecurityDepositHeld;
import com.carsharing.payments.events.SecurityDepositKeptForClaim;
import com.carsharing.payments.events.SecurityDepositLapsed;
import com.carsharing.payments.events.SecurityDepositRefunded;
import com.carsharing.payments.events.SecurityDepositReleased;
import com.carsharing.payments.events.SecurityDepositRenewalFailed;
import com.carsharing.payments.events.TripPaymentAuthorized;
import com.carsharing.payments.events.TripPaymentCaptured;
import com.carsharing.payments.events.TripPaymentDisputeClosed;
import com.carsharing.payments.events.TripPaymentDisputed;
import com.carsharing.payments.events.TripPaymentFailed;
import com.carsharing.payments.events.TripPaymentRefundFailed;
import com.carsharing.payments.events.TripPaymentRefunded;
import com.carsharing.payments.events.TripPaymentVoided;
import com.carsharing.shared.infrastructure.observability.BusinessMetrics;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.List;

import static com.carsharing.shared.infrastructure.observability.BusinessMetrics.NONE;
import static com.carsharing.shared.infrastructure.observability.BusinessMetrics.tag;

/**
 * Business metrics of Payments (migration step 12 v6), counted from Payments' own events just before their
 * transaction commits (see {@code BookingMetrics}). Amounts in the currency's main unit.
 * <ul>
 *   <li>{@code carsharing.trip.payments{event}}: authorized, captured, failed, voided, refunded, refund_failed,
 *       disputed, dispute_closed; {@code carsharing.trip.payments.amount{event, currency}}: captured and refunded;</li>
 *   <li>{@code carsharing.security.deposits{event}}: held, released, kept_for_claim, captured, applied, refunded,
 *       lapsed, renewal_failed; {@code carsharing.security.deposits.amount}: held and captured;</li>
 *   <li>{@code carsharing.mileage.charges{event, detail}}: extra-kilometre charges opened and paid (automatic or
 *       renter_pays), failed, disputed, dispute_decided (the outcome), refunded, refund_failed;
 *       {@code carsharing.mileage.charges.amount}: opened, paid and refunded;</li>
 *   <li>{@code carsharing.claim.charges{event, detail}}: damage claim charges paid (automatic, renter_pays or
 *       recovered after the protection fund paid), reminded, overdue, auto_charge_failed, escalated,
 *       covered_by_platform; {@code carsharing.claim.charges.amount}: paid and covered_by_platform;</li>
 *   <li>{@code carsharing.payment.methods{event}}: cards added and removed.</li>
 * </ul>
 */
@Component
@RequiredArgsConstructor
class PaymentsMetrics {

    static final String TRIP_PAYMENTS = "carsharing.trip.payments";
    static final String TRIP_PAYMENTS_AMOUNT = "carsharing.trip.payments.amount";
    static final String DEPOSITS = "carsharing.security.deposits";
    static final String DEPOSITS_AMOUNT = "carsharing.security.deposits.amount";
    static final String MILEAGE = "carsharing.mileage.charges";
    static final String MILEAGE_AMOUNT = "carsharing.mileage.charges.amount";
    static final String CLAIM_CHARGES = "carsharing.claim.charges";
    static final String CLAIM_CHARGES_AMOUNT = "carsharing.claim.charges.amount";
    static final String PAYMENT_METHODS = "carsharing.payment.methods";

    private final BusinessMetrics metrics;

    @PostConstruct
    void start() {
        List.of("authorized", "captured", "failed", "voided", "refunded", "refund_failed", "disputed", "dispute_closed")
                .forEach(event -> metrics.start(TRIP_PAYMENTS, "event", event));
        List.of("held", "released", "kept_for_claim", "captured", "applied", "refunded", "lapsed", "renewal_failed")
                .forEach(event -> metrics.start(DEPOSITS, "event", event));
        List.of("failed", "disputed", "refunded", "refund_failed")
                .forEach(event -> metrics.start(MILEAGE, "event", event, "detail", NONE));
        List.of("automatic", "renter_pays").forEach(detail -> {
            metrics.start(MILEAGE, "event", "opened", "detail", detail);
            metrics.start(MILEAGE, "event", "paid", "detail", detail);
        });
        List.of("overdue", "auto_charge_failed", "escalated", "covered_by_platform")
                .forEach(event -> metrics.start(CLAIM_CHARGES, "event", event, "detail", NONE));
        List.of("added", "removed").forEach(event -> metrics.start(PAYMENT_METHODS, "event", event));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(TripPaymentAuthorized event) {
        trip("authorized");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(TripPaymentCaptured event) {
        trip("captured");
        metrics.amountMinor(TRIP_PAYMENTS_AMOUNT, event.amountMinor(), event.currency(), "event", "captured");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(TripPaymentFailed event) {
        trip("failed");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(TripPaymentVoided event) {
        trip("voided");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(TripPaymentRefunded event) {
        trip("refunded");
        metrics.amountMinor(TRIP_PAYMENTS_AMOUNT, event.amountMinor(), event.currency(), "event", "refunded");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(TripPaymentRefundFailed event) {
        trip("refund_failed");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(TripPaymentDisputed event) {
        trip("disputed");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(TripPaymentDisputeClosed event) {
        trip("dispute_closed");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(SecurityDepositHeld event) {
        deposit("held");
        metrics.amountMinor(DEPOSITS_AMOUNT, event.amountMinor(), event.currency(), "event", "held");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(SecurityDepositReleased event) {
        deposit("released");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(SecurityDepositKeptForClaim event) {
        deposit("kept_for_claim");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(SecurityDepositCaptured event) {
        deposit("captured");
        metrics.amountMinor(DEPOSITS_AMOUNT, event.amountMinor(), event.currency(), "event", "captured");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(SecurityDepositApplied event) {
        deposit("applied");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(SecurityDepositRefunded event) {
        deposit("refunded");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(SecurityDepositLapsed event) {
        deposit("lapsed");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(SecurityDepositRenewalFailed event) {
        deposit("renewal_failed");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(MileageChargeOpened event) {
        mileage("opened", event.autoCharge() ? "automatic" : "renter_pays");
        metrics.amountMinor(MILEAGE_AMOUNT, event.amountMinor(), event.currency(), "event", "opened");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(MileageChargePaid event) {
        mileage("paid", event.automatic() ? "automatic" : "renter_pays");
        metrics.amountMinor(MILEAGE_AMOUNT, event.amountMinor(), event.currency(), "event", "paid");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(MileageChargeFailed event) {
        mileage("failed", NONE);
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(MileageChargeDisputed event) {
        mileage("disputed", NONE);
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(MileageDisputeDecided event) {
        mileage("dispute_decided", tag(event.outcome()));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(MileageChargeRefunded event) {
        mileage("refunded", NONE);
        metrics.amountMinor(MILEAGE_AMOUNT, event.amountMinor(), event.currency(), "event", "refunded");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(MileageChargeRefundFailed event) {
        mileage("refund_failed", NONE);
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(ClaimChargePaid event) {
        claim("paid", event.coveredByPlatform() ? "recovered" : event.automatic() ? "automatic" : "renter_pays");
        metrics.amountMinor(CLAIM_CHARGES_AMOUNT, event.amountMinor(), event.currency(), "event", "paid");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(ClaimChargeReminderIssued event) {
        claim("reminded", NONE);
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(ClaimChargeOverdue event) {
        claim("overdue", NONE);
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(ClaimAutoChargeFailed event) {
        claim("auto_charge_failed", NONE);
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(ClaimChargeEscalated event) {
        claim("escalated", NONE);
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(ClaimChargeCoveredByPlatform event) {
        claim("covered_by_platform", NONE);
        metrics.amountMinor(CLAIM_CHARGES_AMOUNT, event.amountMinor(), event.currency(), "event", "covered_by_platform");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(PaymentMethodAdded event) {
        metrics.count(PAYMENT_METHODS, "event", "added");
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT, fallbackExecution = true)
    void on(PaymentMethodRemoved event) {
        metrics.count(PAYMENT_METHODS, "event", "removed");
    }

    private void trip(String event) {
        metrics.count(TRIP_PAYMENTS, "event", event);
    }

    private void deposit(String event) {
        metrics.count(DEPOSITS, "event", event);
    }

    private void mileage(String event, String detail) {
        metrics.count(MILEAGE, "event", event, "detail", detail);
    }

    private void claim(String event, String detail) {
        metrics.count(CLAIM_CHARGES, "event", event, "detail", detail);
    }
}
