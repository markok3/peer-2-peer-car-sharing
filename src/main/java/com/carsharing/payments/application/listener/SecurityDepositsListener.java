package com.carsharing.payments.application.listener;

import com.carsharing.booking.events.BookingCancelled;
import com.carsharing.booking.events.BookingCompleted;
import com.carsharing.booking.events.BookingConfirmed;
import com.carsharing.claims.events.DamageClaimFiled;
import com.carsharing.claims.events.DamageClaimWithdrawn;
import com.carsharing.payments.application.service.IClaimChargeService;
import com.carsharing.payments.application.service.ISecurityDepositService;
import com.carsharing.payments.domain.model.Amount;
import com.carsharing.payments.events.SecurityDepositApplied;
import com.carsharing.payments.events.SecurityDepositLapsed;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Security deposit v1: Booking's events open, cancel and time the trip's deposit; Claims' events keep it for a claim
 * or let it go; and when the deposit paid (part of) a claim, or lapsed after the claim was settled, the renter's
 * charge for the rest is opened (Payments' own events, so the provider call that took the money is never undone by a
 * later failure). Every step is idempotent.
 */
@Component("paymentsSecurityDepositsListener")
@RequiredArgsConstructor
public class SecurityDepositsListener {

    private final ISecurityDepositService deposits;
    private final IClaimChargeService claimCharges;

    @ApplicationModuleListener
    void on(BookingConfirmed event) {
        if (Objects.nonNull(event.securityDeposit()) && event.securityDeposit().isPositive()) {
            deposits.bookingConfirmed(event.bookingId(), event.renterId(), event.hostId(), event.carName(),
                    event.securityDeposit().amount(), event.securityDeposit().currency(), event.startDate(),
                    event.paymentAuthorizationId());
        }
    }

    @ApplicationModuleListener
    void on(BookingCancelled event) {
        deposits.bookingCancelled(event.bookingId());
    }

    @ApplicationModuleListener
    void on(BookingCompleted event) {
        deposits.tripEnded(event.bookingId(), event.occurredAt());
    }

    @ApplicationModuleListener
    void on(DamageClaimFiled event) {
        deposits.claimFiled(event.claimId(), event.bookingId(), event.claimedAmount(), event.currency());
    }

    @ApplicationModuleListener
    void on(DamageClaimWithdrawn event) {
        deposits.claimClosed(event.claimId(), event.bookingId());
    }

    /** The deposit paid part (or all) of the claim: the renter owes the rest through the Resolution centre. */
    @ApplicationModuleListener
    void on(SecurityDepositApplied event) {
        claimCharges.claimOwed(event.claimId(), event.bookingId(), event.renterId(), event.hostId(), event.carName(),
                new Amount(event.claimOwedMinor(), event.currency()).major(), event.currency(),
                event.appliedMinor());
    }

    /** The hold ran out before the settled claim could be taken from it: the whole claim is collected as usual. */
    @ApplicationModuleListener
    void on(SecurityDepositLapsed event) {
        if (Objects.nonNull(event.claimId()) && Objects.nonNull(event.claimOwedMinor())
                && event.claimOwedMinor() > 0) {
            claimCharges.claimOwed(event.claimId(), event.bookingId(), event.renterId(), event.hostId(),
                    event.carName(), new Amount(event.claimOwedMinor(), event.currency()).major(), event.currency(),
                    0);
        }
    }
}
