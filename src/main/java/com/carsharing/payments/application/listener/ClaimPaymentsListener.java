package com.carsharing.payments.application.listener;

import com.carsharing.claims.events.DamageClaimAnswered;
import com.carsharing.claims.events.DamageClaimDecided;
import com.carsharing.payments.application.service.IClaimChargeService;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * A renter owes money for a damage claim once they accepted it or our team approved an amount (claims v2): Payments
 * opens what they pay in the resolution centre. Claims decides; Payments only takes the money.
 */
@Component("paymentsClaimEventsListener")
@RequiredArgsConstructor
public class ClaimPaymentsListener {

    private final IClaimChargeService claimCharges;

    @ApplicationModuleListener
    void on(DamageClaimAnswered event) {
        if ("ACCEPTED".equals(event.answer())) {
            claimCharges.claimOwed(event.claimId(), event.bookingId(), event.renterId(), event.hostId(),
                    event.carName(), event.claimedAmount(), event.currency());
        }
    }

    @ApplicationModuleListener
    void on(DamageClaimDecided event) {
        if (Objects.nonNull(event.approvedAmount()) && event.approvedAmount().signum() > 0) {
            claimCharges.claimOwed(event.claimId(), event.bookingId(), event.renterId(), event.hostId(),
                    event.carName(), event.approvedAmount(), event.currency());
        }
    }
}
