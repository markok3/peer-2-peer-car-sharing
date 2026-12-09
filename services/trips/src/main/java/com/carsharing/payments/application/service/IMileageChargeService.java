package com.carsharing.payments.application.service;

import com.carsharing.booking.events.TripMileage;
import com.carsharing.payments.application.dto.DecideMileageDisputeRequest;
import com.carsharing.payments.application.dto.DisputeMileageRequest;
import com.carsharing.payments.application.dto.MileageChargeResponse;
import com.carsharing.payments.application.dto.PayMileageRequest;
import com.carsharing.payments.application.dto.StaffMileageChargeResponse;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Charges for the kilometres a trip went over its allowance (extra mileage v1): opened from Booking's
 * {@code BookingCompleted}, charged at once to the trip's card when the renter agreed at checkout, otherwise paid by
 * the renter on the trip's page; disputed by the renter and decided by our team.
 */
public interface IMileageChargeService {

    /**
     * The trip ended over its allowance: opens the charge (once) and charges the trip's card when allowed. Sent again
     * (the event delivered again) it finishes an automatic attempt the provider never answered.
     */
    void tripEnded(UUID bookingId, UUID renterId, UUID hostId, String carName, TripMileage mileage);

    /** The trip's charge, for its renter or host; empty when the trip has none. */
    Optional<MileageChargeResponse> forTrip(UUID actor, UUID bookingId);

    /** The renter's charges, newest first. */
    List<MileageChargeResponse> listOwed(UUID renter);

    /** The host's charges (their cars' trips), newest first. */
    List<MileageChargeResponse> listHosted(UUID host);

    MileageChargeResponse pay(UUID renter, UUID bookingId, PayMileageRequest request);

    /** After 3-D Secure: reads the attempt from the provider. */
    MileageChargeResponse confirm(UUID renter, UUID bookingId);

    MileageChargeResponse dispute(UUID renter, UUID bookingId, DisputeMileageRequest request);

    // --- Staff -----------------------------------------------------------------------------------------------------

    StaffMileageChargeResponse staffGet(UUID bookingId);

    /** Open disputes, oldest first. */
    List<StaffMileageChargeResponse> openDisputes();

    /** Decides an open dispute and sends any refund at once (a failed send is tried again by the refunds job). */
    StaffMileageChargeResponse decide(UUID staffId, UUID bookingId, DecideMileageDisputeRequest request);

    // --- Provider --------------------------------------------------------------------------------------------------

    /** A webhook about a charge request: re-reads it. {@code false} when it isn't a mileage charge's. */
    boolean refreshFromProvider(String intentReference);

    /** A webhook about a refund: re-reads it. {@code false} when it isn't a mileage charge's. */
    boolean refreshRefundFromProvider(String refundReference);

    /** Sends decided refunds a crash or an unreachable provider interrupted, and re-reads pending ones. */
    void finishPendingRefunds();
}
