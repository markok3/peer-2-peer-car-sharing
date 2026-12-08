package com.carsharing.balances.application.listener;

import com.carsharing.balances.application.service.IHostEarningService;
import com.carsharing.payments.events.ClaimChargeCoveredByPlatform;
import com.carsharing.payments.events.ClaimChargePaid;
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
