package com.carsharing.payments.application.port;

import com.carsharing.payments.domain.model.Amount;
import com.carsharing.payments.domain.model.ClaimChargeId;
import com.carsharing.payments.domain.model.GatewayReference;
import com.carsharing.payments.domain.model.MileageChargeId;
import com.carsharing.payments.domain.model.RefundId;
import com.carsharing.payments.domain.model.RenterId;
import com.carsharing.payments.domain.model.SecurityDepositId;
import com.carsharing.payments.domain.model.TripPaymentId;
import java.util.Map;
import java.util.UUID;

/**
 * The only door to the payment provider, in Payments' own language. Adapters: {@code FakePaymentGateway} (local
 * development, no network) and {@code StripePaymentGateway}; chosen by {@code app.payments.gateway}. Provider types,
 * ids and names never leave the adapter: the domain stores {@link GatewayReference}s it cannot read.
 * <p>
 * Every call that creates something at the provider sends an idempotency key made from our own ids, so a retried call
 * never creates it twice. Failures to reach the provider are {@link PaymentProviderUnavailableException}.
 */
public interface IPaymentGateway {

    /** {@code fake} or {@code stripe}; tells the frontend which card fields to show. */
    String provider();

    /** Opens the renter as a payer at the provider (once per renter). */
    GatewayReference openPayer(RenterId renterId);

    /**
     * Starts saving a card for this payer. The returned {@code clientToken} lets the provider's card fields in the
     * browser confirm the card with the bank (3-D Secure if asked); it is never stored or logged.
     *
     * @param attemptId our id of this attempt, used as the idempotency key
     */
    CardSetup startCardSetup(GatewayReference payer, RenterId renterId, UUID attemptId);

    /**
     * Reads a card setup back from the provider (never trusting the browser): it must have succeeded and belong to
     * this payer, otherwise {@link CardSetupNotConfirmedException}.
     */
    ConfirmedCard completeCardSetup(GatewayReference payer, String setupId);

    /** The renter removed the card: the provider forgets it, so it can never be charged again. Idempotent. */
    void forgetCard(GatewayReference card);

    /**
     * Holds {@code amount} on the renter's saved card for a trip, to be charged later ({@link #capture}). Idempotent
     * per trip payment: asking again returns the same hold. A refusal by the bank is a {@code FAILED} result, not an
     * exception.
     */
    HoldResult authorize(TripPaymentId payment, GatewayReference payer, GatewayReference card, Amount amount);

    /** The hold's current state at the provider. */
    HoldResult readHold(GatewayReference hold);

    /** Charges the full held amount. Idempotent: an already charged hold returns {@code CAPTURED}. */
    HoldResult capture(TripPaymentId payment, GatewayReference hold);

    /** Releases the hold without charging. Idempotent: an already released hold returns {@code CANCELED}. */
    HoldResult release(TripPaymentId payment, GatewayReference hold);

    /**
     * Pays {@code amount} of a charged hold back to the renter's card. Idempotent per refund: asking again returns the
     * same refund.
     */
    /**
     * Charges {@code amount} on the renter's saved card at once, for a damage claim the renter owes (claims v2):
     * {@code CAPTURED} (paid, with the charge), {@code ACTION_REQUIRED} (3-D Secure), {@code PROCESSING} or
     * {@code FAILED}. The same {@code idempotencyKey} is the same charge.
     */
    HoldResult chargeClaim(ClaimChargeId claim, String idempotencyKey, GatewayReference payer, GatewayReference card,
                           Amount amount);

    /**
     * Charges {@code amount} on the renter's saved card without them (claims v3: an overdue damage claim, as they
     * agreed at checkout): a merchant-initiated charge. {@code CAPTURED}, {@code PROCESSING} or {@code FAILED} (also
     * when the bank wants the renter to confirm it: they pay in the Resolution centre then); never
     * {@code ACTION_REQUIRED}. The same {@code idempotencyKey} is the same charge.
     */
    HoldResult chargeClaimOffSession(ClaimChargeId claim, String idempotencyKey, GatewayReference payer,
                                     GatewayReference card, Amount amount);

    /** Cancels a claim charge still waiting for the renter (3-D Secure); a paid one is only read back. */
    HoldResult cancelClaimCharge(String idempotencyKey, GatewayReference intent);

    RefundResult refund(RefundId refund, TripPaymentId payment, GatewayReference hold, Amount amount);

    // --- Extra kilometres (extra mileage v1) ----------------------------------------------------------------------

    /**
     * Charges {@code amount} for the kilometres a trip went over its allowance on the renter's saved card, at once.
     * On-session (the renter pays on the trip page): {@code CAPTURED}, {@code ACTION_REQUIRED} (3-D Secure),
     * {@code PROCESSING} or {@code FAILED}. Off-session (at check-out, as the renter agreed when they booked): never
     * {@code ACTION_REQUIRED}, a bank that wants the renter is {@code FAILED}. The same {@code idempotencyKey} is the
     * same charge.
     */
    HoldResult chargeMileage(MileageChargeId charge, String idempotencyKey, GatewayReference payer,
                             GatewayReference card, Amount amount, boolean offSession);

    /** Gives {@code amount} of a mileage charge back to the renter's card (our team decided a dispute). */
    RefundResult refundMileage(String idempotencyKey, GatewayReference intent, Amount amount);

    // --- Security deposits (security deposit v1) ------------------------------------------------------------------

    /**
     * Holds a trip's security deposit on the renter's saved card, to be taken only for a damage claim. On-session (the
     * renter is there): {@code AUTHORIZED} with {@code expiresAt}, {@code ACTION_REQUIRED} (3-D Secure) or
     * {@code FAILED}. Off-session (a renewal without the renter, as they agreed at checkout): never
     * {@code ACTION_REQUIRED}, a bank that wants the renter is {@code FAILED}. The same {@code idempotencyKey} is the
     * same hold.
     */
    HoldResult holdDeposit(SecurityDepositId deposit, String idempotencyKey, GatewayReference payer,
                           GatewayReference card, Amount amount, boolean offSession);

    /** Takes {@code amountMinor} (at most the held amount) from a deposit's hold; the rest of the hold goes. */
    HoldResult captureDeposit(String idempotencyKey, GatewayReference hold, long amountMinor);

    /** Lets a deposit's hold (or an unfinished hold request) go. Idempotent: a released hold returns {@code CANCELED}. */
    HoldResult releaseDeposit(String idempotencyKey, GatewayReference hold);

    /** Gives {@code amount} of the money taken from a deposit back to the renter's card. */
    RefundResult refundDeposit(String idempotencyKey, GatewayReference payment, Amount amount);

    /** The refund's current state at the provider. */
    RefundResult readRefund(GatewayReference refund);

    /** The dispute's current state at the provider (a renter's bank taking back a charge). */
    DisputeResult readDispute(GatewayReference dispute);

    /**
     * Checks a webhook's signature on the raw body and reads the event. Unsigned, wrongly signed or stale requests
     * are {@link InvalidWebhookException}.
     *
     * @param headers the request headers, names in lower case
     */
    GatewayEvent readWebhook(Map<String, String> headers, String body);
}
