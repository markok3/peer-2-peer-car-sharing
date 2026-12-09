package com.carsharing.payments.application.service;

import com.carsharing.payments.application.dto.HoldDepositRequest;
import com.carsharing.payments.application.dto.SecurityDepositResponse;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Trips' security deposits (security deposit v1): opened with the booking, held by the renter before the trip, renewed,
 * let go a day after the return, or kept and used for a damage claim. Every call to the provider is made outside a
 * transaction, after the decision is stored.
 */
public interface ISecurityDepositService {

    // --- From Booking's and Claims' events (idempotent) ----------------------------------------------------------------

    /** A booking whose car asks for a deposit was confirmed. */
    void bookingConfirmed(UUID bookingId, UUID renterId, UUID hostId, String carName, BigDecimal amount,
                          String currency, LocalDate pickUpDate, UUID paymentAuthorizationId);

    void bookingCancelled(UUID bookingId);

    void tripEnded(UUID bookingId, Instant endedAt);

    void claimFiled(UUID claimId, UUID bookingId, BigDecimal claimed, String currency);

    /**
     * The renter owes {@code owed} for the claim (0: denied or withdrawn). The deposit pays it first.
     *
     * @return whether the deposit takes part; when it does, the claim's charge for the rest is opened from its own
     *         events ({@code SecurityDepositApplied}, {@code SecurityDepositLapsed}); when not, open it now
     */
    boolean claimSettled(UUID claimId, UUID bookingId, BigDecimal owed, String currency);

    /** The claim ended without money owed (withdrawn, or denied): the deposit is let go (or its money given back). */
    void claimClosed(UUID claimId, UUID bookingId);

    // --- Renters and hosts ------------------------------------------------------------------------------------------

    /** The trip's renter or host. Empty when the trip has no deposit. */
    Optional<SecurityDepositResponse> get(UUID actor, UUID bookingId);

    /** The renter places (or renews) the hold; may need 3-D Secure ({@code clientToken}). */
    SecurityDepositResponse hold(UUID actor, UUID bookingId, HoldDepositRequest request);

    /** After 3-D Secure: the hold is read back from the provider. */
    SecurityDepositResponse confirm(UUID actor, UUID bookingId);

    // --- Booking's port, staff, webhooks and the job ----------------------------------------------------------------

    boolean isSecured(UUID bookingId);

    Optional<SecurityDepositResponse> forStaff(UUID bookingId);

    /** @return whether the provider object is one of the deposits' holds */
    boolean refreshFromProvider(String intentReference);

    /** @return whether the refund is one of the deposits' */
    boolean refreshRefundFromProvider(String refundReference);

    List<UUID> depositsToLookAfter();

    /** Takes every step that is due for this deposit now (renew, release, secure, lapse, capture, refund). */
    void lookAfter(UUID bookingId);
}
