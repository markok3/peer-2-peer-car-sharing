package com.carsharing.payments.application.port;

import com.carsharing.payments.domain.model.GatewayReference;
import com.carsharing.payments.domain.model.RenterId;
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
     * Checks a webhook's signature on the raw body and reads the event. Unsigned, wrongly signed or stale requests
     * are {@link InvalidWebhookException}.
     *
     * @param headers the request headers, names in lower case
     */
    GatewayEvent readWebhook(Map<String, String> headers, String body);
}
