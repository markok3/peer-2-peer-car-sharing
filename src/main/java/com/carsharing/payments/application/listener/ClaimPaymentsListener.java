package com.carsharing.payments.application.listener;

import com.carsharing.claims.events.DamageClaimAnswered;
import com.carsharing.claims.events.DamageClaimDecided;
import com.carsharing.payments.application.service.IClaimChargeService;
import com.carsharing.payments.application.service.ISecurityDepositService;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * A renter owes money for a damage claim once they accepted it or our team approved an amount (claims v2): Payments
 * opens what they pay in the resolution centre. Claims decides; Payments only takes the money. Security deposit v1: a
 * deposit kept for the claim pays it first; the charge for the rest is then opened from the deposit's own events.
 * A claim denied with nothing owed lets the deposit go.
 */
@Component("paymentsClaimEventsListener")
@RequiredArgsConstructor
public class ClaimPaymentsListener {

    private final IClaimChargeService claimCharges;
    private final ISecurityDepositService deposits;

    @ApplicationModuleListener
    void on(DamageClaimAnswered event) {
        if ("ACCEPTED".equals(event.answer()) && !deposits.claimSettled(event.claimId(), event.bookingId(),
                event.claimedAmount(), event.currency())) {
            claimCharges.claimOwed(event.claimId(), event.bookingId(), event.renterId(), event.hostId(),
                    event.carName(), event.claimedAmount(), event.currency(), 0);
        }
    }

    @ApplicationModuleListener
    void on(DamageClaimDecided event) {
        if (Objects.isNull(event.approvedAmount()) || event.approvedAmount().signum() <= 0) {
            deposits.claimClosed(event.claimId(), event.bookingId());
            return;
        }
        if (!deposits.claimSettled(event.claimId(), event.bookingId(), event.approvedAmount(), event.currency())) {
            claimCharges.claimOwed(event.claimId(), event.bookingId(), event.renterId(), event.hostId(),
                    event.carName(), event.approvedAmount(), event.currency(), 0);
        }
    }
}
