package com.carsharing.balances.application.service;

import com.carsharing.balances.domain.model.HostEarningId;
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
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** The host's share of each charged trip, from charge to release. Every step is idempotent. */
public interface IHostEarningService {

    /** The renter was charged: the host earns the price minus the platform fee, pending until after the trip. */
    void tripCharged(TripPaymentCaptured event);

    /** Money went back to the renter: taken back from the fee and the host's share. */
    void tripRefunded(TripPaymentRefunded event);

    /** A renter paid for a damage claim (claims v2): the host earns all of it. Idempotent by the claim. */
    void claimPaid(ClaimChargePaid event);

    /** Claims v3: the protection fund pays the host a claim the renter left unpaid. */
    void claimCovered(ClaimChargeCoveredByPlatform event);

    /** A renter's security deposit was taken for a damage claim (security deposit v1): held for the renter. */
    void depositCaptured(SecurityDepositCaptured event);

    /** Part or all of a taken deposit paid the claim: the host's, with no fee, released and paid out like a claim. */
    void depositApplied(SecurityDepositApplied event);

    /** What the claim didn't need of a taken deposit went back to the renter. */
    void depositRefunded(SecurityDepositRefunded event);

    /** Extra mileage v1: a renter paid for a trip's extra km; the host earns it like the trip, less the fee. */
    void mileagePaid(MileageChargePaid event);

    /** Extra mileage v1: part or all of a mileage charge went back to the renter after a dispute. */
    void mileageRefunded(MileageChargeRefunded event);

    /** Extra mileage v1: the renter disputes the mileage charge; its earning waits for our team. */
    void mileageDisputed(MileageChargeDisputed event);

    /** Extra mileage v1: our team decided; the earning is released as usual (any refund is booked on its own). */
    void mileageDisputeDecided(MileageDisputeDecided event);

    /** A renter's bank disputes the trip's payment: the money is held against the host, whose payouts stop. */
    void disputeOpened(TripPaymentDisputed event);

    /** The bank decided: won, the money is back; lost, the platform bears it and the host keeps their share. */
    void disputeClosed(TripPaymentDisputeClosed event);

    /** The trip ended or the booking was cancelled: the dispute window starts. */
    void bookingSettled(UUID bookingId, Instant at);

    /** Earnings whose dispute window is over. */
    List<HostEarningId> dueForRelease();

    /** Makes the earning's remaining share available to the host, if it is due. */
    void release(HostEarningId id);
}
