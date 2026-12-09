package com.carsharing.balances.application.listener;

import com.carsharing.balances.application.service.IHostEarningService;
import com.carsharing.payments.events.ClaimChargeCoveredByPlatform;
import com.carsharing.payments.events.ClaimChargePaid;
import com.carsharing.payments.events.MileageChargeDisputed;
import com.carsharing.payments.events.MileageChargePaid;
import com.carsharing.payments.events.MileageChargeRefunded;
import com.carsharing.payments.events.MileageDisputeDecided;
import com.carsharing.payments.events.SecurityDepositApplied;
import com.carsharing.payments.events.SecurityDepositCaptured;
import com.carsharing.payments.events.SecurityDepositRefunded;
import com.carsharing.payments.events.TripPaymentCaptured;
import com.carsharing.payments.events.TripPaymentDisputeClosed;
import com.carsharing.payments.events.TripPaymentDisputed;
import com.carsharing.payments.events.TripPaymentRefunded;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Payments' money facts become the host's earnings and ledger entries. A failure is rethrown, so the event
 * publication registry delivers the event again; every step is idempotent.
 */
@Component
@RequiredArgsConstructor
public class PaymentsBalancesListener {

    private final IHostEarningService hostEarnings;

    @ApplicationModuleListener
    void on(TripPaymentCaptured event) {
        hostEarnings.tripCharged(event);
    }

    /** A renter paid for a damage claim (claims v2). */
    @ApplicationModuleListener
    void on(ClaimChargePaid event) {
        hostEarnings.claimPaid(event);
    }

    /** The renter left a damage claim unpaid: the protection fund pays the host (claims v3). */
    @ApplicationModuleListener
    void on(ClaimChargeCoveredByPlatform event) {
        hostEarnings.claimCovered(event);
    }

    /** A renter paid for a trip's extra kilometres (extra mileage v1). */
    @ApplicationModuleListener
    void on(MileageChargePaid event) {
        hostEarnings.mileagePaid(event);
    }

    /** Part or all of a mileage charge went back to the renter after a dispute. */
    @ApplicationModuleListener
    void on(MileageChargeRefunded event) {
        hostEarnings.mileageRefunded(event);
    }

    /** The renter disputes the mileage charge: the host's share waits for our team. */
    @ApplicationModuleListener
    void on(MileageChargeDisputed event) {
        hostEarnings.mileageDisputed(event);
    }

    /** Our team decided a mileage dispute. */
    @ApplicationModuleListener
    void on(MileageDisputeDecided event) {
        hostEarnings.mileageDisputeDecided(event);
    }

    /** A renter's security deposit was taken for a damage claim (security deposit v1). */
    @ApplicationModuleListener
    void on(SecurityDepositCaptured event) {
        hostEarnings.depositCaptured(event);
    }

    /** The taken deposit paid the claim, all or part of it. */
    @ApplicationModuleListener
    void on(SecurityDepositApplied event) {
        hostEarnings.depositApplied(event);
    }

    /** What the claim didn't need of the deposit went back to the renter. */
    @ApplicationModuleListener
    void on(SecurityDepositRefunded event) {
        hostEarnings.depositRefunded(event);
    }

    @ApplicationModuleListener
    void on(TripPaymentRefunded event) {
        hostEarnings.tripRefunded(event);
    }

    @ApplicationModuleListener
    void on(TripPaymentDisputed event) {
        hostEarnings.disputeOpened(event);
    }

    @ApplicationModuleListener
    void on(TripPaymentDisputeClosed event) {
        hostEarnings.disputeClosed(event);
    }
}
