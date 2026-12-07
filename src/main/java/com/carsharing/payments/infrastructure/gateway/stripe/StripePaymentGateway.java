package com.carsharing.payments.infrastructure.gateway.stripe;

import com.carsharing.payments.application.config.PaymentsProperties;
import com.carsharing.payments.application.enums.GatewayEventKind;
import com.carsharing.payments.application.port.CardSetup;
import com.carsharing.payments.application.port.CardSetupNotConfirmedException;
import com.carsharing.payments.application.port.ConfirmedCard;
import com.carsharing.payments.application.port.GatewayEvent;
import com.carsharing.payments.application.port.IPaymentGateway;
import com.carsharing.payments.application.port.InvalidWebhookException;
import com.carsharing.payments.application.port.PaymentProviderUnavailableException;
import com.carsharing.payments.domain.model.CardDetails;
import com.carsharing.payments.domain.model.GatewayReference;
import com.carsharing.payments.domain.model.RenterId;
import com.stripe.StripeClient;
import com.stripe.exception.InvalidRequestException;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Customer;
import com.stripe.model.Event;
import com.stripe.model.PaymentMethod;
import com.stripe.model.SetupIntent;
import com.stripe.net.RequestOptions;
import com.stripe.param.CustomerCreateParams;
import com.stripe.param.SetupIntentCreateParams;
import com.stripe.param.SetupIntentRetrieveParams;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/**
 * Payments' Stripe adapter ({@code app.payments.gateway=stripe}): the only class of Payments that knows Stripe.
 * <ul>
 *   <li>Payer = Customer (metadata: our renter id only, no name or email).</li>
 *   <li>Card setup = SetupIntent ({@code usage=off_session}, cards only); the browser confirms it with Stripe's
 *       Payment Element, then {@link #completeCardSetup} re-reads it: it must have succeeded and belong to this
 *       payer's Customer, and only brand, last 4, expiry, fingerprint and the typed name are kept.</li>
 *   <li>Every POST carries an idempotency key made from our ids.</li>
 *   <li>Webhooks: signature checked on the raw body with the endpoint's secret and Stripe's 5-minute tolerance;
 *       live events are refused unless live mode is on.</li>
 * </ul>
 * Logs carry our ids and Stripe object ids, never client secrets or card data.
 */
@Component
@ConditionalOnProperty(name = "app.payments.gateway", havingValue = "stripe")
@RequiredArgsConstructor
public class StripePaymentGateway implements IPaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(StripePaymentGateway.class);

    private static final JsonMapper JSON = JsonMapper.builder().build();

    private final StripeClient stripe;
    private final PaymentsProperties properties;

    @Override
    public String provider() {
        return "stripe";
    }

    @Override
    public GatewayReference openPayer(RenterId renterId) {
        CustomerCreateParams params = CustomerCreateParams.builder()
                .putMetadata("renter_id", renterId.toString())
                .build();
        Customer customer = call("open payer", () -> stripe.v1().customers().create(params,
                idempotent("payer:" + renterId)));
        return new GatewayReference(customer.getId());
    }

    @Override
    public CardSetup startCardSetup(GatewayReference payer, RenterId renterId, UUID attemptId) {
        SetupIntentCreateParams params = SetupIntentCreateParams.builder()
                .setCustomer(payer.value())
                .setUsage(SetupIntentCreateParams.Usage.OFF_SESSION)
                .addAllowedPaymentMethodType(SetupIntentCreateParams.AllowedPaymentMethodType.CARD)
                .putMetadata("renter_id", renterId.toString())
                .build();
        SetupIntent setup = call("start card setup", () -> stripe.v1().setupIntents().create(params,
                idempotent("card-setup:" + attemptId)));
        return new CardSetup(setup.getId(), setup.getClientSecret());
    }

    @Override
    public ConfirmedCard completeCardSetup(GatewayReference payer, String setupId) {
        SetupIntentRetrieveParams params = SetupIntentRetrieveParams.builder().addExpand("payment_method").build();
        SetupIntent setup;
        try {
            setup = stripe.v1().setupIntents().retrieve(setupId, params, RequestOptions.getDefault());
        } catch (InvalidRequestException notFound) {
            throw new CardSetupNotConfirmedException("This card wasn't confirmed. Please add it again.");
        } catch (StripeException ex) {
            throw unavailable("read card setup", ex);
        }
        if (!payer.value().equals(setup.getCustomer())) {
            log.warn("Card setup {} does not belong to payer {}", setupId, payer);
            throw new CardSetupNotConfirmedException("This card wasn't confirmed. Please add it again.");
        }
        if (!"succeeded".equals(setup.getStatus())) {
            throw new CardSetupNotConfirmedException("Your bank hasn't confirmed this card. Please try again.");
        }
        PaymentMethod method = setup.getPaymentMethodObject();
        if (Objects.isNull(method) || Objects.isNull(method.getCard())) {
            throw new CardSetupNotConfirmedException("Only cards can be saved.");
        }
        PaymentMethod.Card card = method.getCard();
        String holderName = Optional.ofNullable(method.getBillingDetails())
                .map(PaymentMethod.BillingDetails::getName).orElse(null);
        CardDetails details = new CardDetails(card.getBrand(), card.getLast4(), card.getExpMonth().intValue(),
                card.getExpYear().intValue(), card.getFingerprint(), holderName);
        return new ConfirmedCard(new GatewayReference(method.getId()), details);
    }

    @Override
    public void forgetCard(GatewayReference card) {
        try {
            stripe.v1().paymentMethods().detach(card.value(), RequestOptions.getDefault());
        } catch (InvalidRequestException alreadyDetached) {
            log.info("Card {} was already forgotten at Stripe", card);
        } catch (StripeException ex) {
            throw unavailable("forget card", ex);
        }
    }

    @Override
    public GatewayEvent readWebhook(Map<String, String> headers, String body) {
        String signature = headers.get("stripe-signature");
        if (Objects.isNull(signature) || signature.isBlank()) {
            throw new InvalidWebhookException("no Stripe-Signature header");
        }
        Event event;
        try {
            event = stripe.constructEvent(body, signature, properties.stripe().webhookSecret());
        } catch (SignatureVerificationException ex) {
            throw new InvalidWebhookException("bad or stale signature");
        } catch (RuntimeException ex) {
            throw new InvalidWebhookException("unreadable event");
        }
        if (Boolean.TRUE.equals(event.getLivemode()) && !properties.liveMode()) {
            throw new InvalidWebhookException("live event " + event.getId() + " while live mode is off");
        }
        return new GatewayEvent(event.getId(), event.getType(), kindOf(event.getType()), objectId(body));
    }

    private static GatewayEventKind kindOf(String type) {
        return switch (type) {
            case "payment_intent.amount_capturable_updated" -> GatewayEventKind.HOLD_SUCCEEDED;
            case "payment_intent.payment_failed" -> GatewayEventKind.HOLD_FAILED;
            case "payment_intent.canceled" -> GatewayEventKind.HOLD_CANCELED;
            case "payment_intent.succeeded" -> GatewayEventKind.CHARGE_SUCCEEDED;
            case "charge.refund.updated", "refund.updated", "refund.failed" -> GatewayEventKind.REFUND_UPDATED;
            case "charge.dispute.created" -> GatewayEventKind.DISPUTE_OPENED;
            default -> GatewayEventKind.IGNORED;
        };
    }

    /** {@code data.object.id} of a verified event (the object is re-read from Stripe before anything is done). */
    private static String objectId(String body) {
        try {
            JsonNode id = JSON.readTree(body).path("data").path("object").path("id");
            return id.isString() ? id.asString() : null;
        } catch (RuntimeException ex) {
            return null;
        }
    }

    private static RequestOptions idempotent(String key) {
        return RequestOptions.builder().setIdempotencyKey(key).build();
    }

    private <T> T call(String what, StripeCall<T> call) {
        try {
            return call.run();
        } catch (StripeException ex) {
            throw unavailable(what, ex);
        }
    }

    private static PaymentProviderUnavailableException unavailable(String what, StripeException ex) {
        log.error("Stripe call '{}' failed: status {}, code {}, request {}", what, ex.getStatusCode(), ex.getCode(),
                ex.getRequestId());
        return new PaymentProviderUnavailableException("Stripe call '" + what + "' failed", ex);
    }

    @FunctionalInterface
    private interface StripeCall<T> {
        T run() throws StripeException;
    }
}
