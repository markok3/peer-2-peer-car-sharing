package com.carsharing.payments.infrastructure.gateway.stripe;

import com.carsharing.payments.application.config.PaymentsProperties;
import com.carsharing.payments.application.enums.GatewayEventKind;
import com.carsharing.payments.application.enums.HoldStatus;
import com.carsharing.payments.application.enums.RefundOutcome;
import com.carsharing.payments.application.port.CardSetup;
import com.carsharing.payments.application.port.CardSetupNotConfirmedException;
import com.carsharing.payments.application.port.ConfirmedCard;
import com.carsharing.payments.application.port.DisputeResult;
import com.carsharing.payments.application.port.GatewayEvent;
import com.carsharing.payments.application.port.HoldResult;
import com.carsharing.payments.application.port.IPaymentGateway;
import com.carsharing.payments.application.port.InvalidWebhookException;
import com.carsharing.payments.application.port.PaymentProviderUnavailableException;
import com.carsharing.payments.application.port.RefundResult;
import com.carsharing.payments.domain.enums.DisputeStatus;
import com.carsharing.payments.domain.model.Amount;
import com.carsharing.payments.domain.model.CardDetails;
import com.carsharing.payments.domain.model.ClaimChargeId;
import com.carsharing.payments.domain.model.GatewayReference;
import com.carsharing.payments.domain.model.MileageChargeId;
import com.carsharing.payments.domain.model.RefundId;
import com.carsharing.payments.domain.model.RenterId;
import com.carsharing.payments.domain.model.SecurityDepositId;
import com.carsharing.payments.domain.model.TripPaymentId;
import com.stripe.StripeClient;
import com.stripe.exception.CardException;
import com.stripe.exception.InvalidRequestException;
import com.stripe.exception.SignatureVerificationException;
import com.stripe.exception.StripeException;
import com.stripe.model.Charge;
import com.stripe.model.Customer;
import com.stripe.model.Dispute;
import com.stripe.model.Event;
import com.stripe.model.PaymentIntent;
import com.stripe.model.PaymentMethod;
import com.stripe.model.Refund;
import com.stripe.model.SetupIntent;
import com.stripe.model.StripeError;
import com.stripe.net.RequestOptions;
import com.stripe.param.CustomerCreateParams;
import com.stripe.param.PaymentIntentCancelParams;
import com.stripe.param.PaymentIntentCaptureParams;
import com.stripe.param.PaymentIntentCreateParams;
import com.stripe.param.PaymentIntentRetrieveParams;
import com.stripe.param.RefundCreateParams;
import com.stripe.param.SetupIntentCreateParams;
import com.stripe.param.SetupIntentRetrieveParams;
import java.time.Duration;
import java.time.Instant;
import java.util.Locale;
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
 *   <li>Trip payment = PaymentIntent with {@code capture_method=manual}, confirmed at once with the saved card
 *       ({@code use_stripe_sdk}, so 3-D Secure runs with {@code stripe.handleNextAction} in the browser); captured
 *       when the booking is confirmed, cancelled otherwise. Amount and currency come from our quote and are checked
 *       on the way back.</li>
 *   <li>Refund = Refund on the PaymentIntent, for the amount our refund policy gives (never more than charged:
 *       Stripe refuses that too).</li>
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

    /** Used only if Stripe does not say until when a hold can be captured (7 days for online card payments). */
    private static final Duration DEFAULT_HOLD_LIFETIME = Duration.ofDays(7);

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
    public HoldResult authorize(TripPaymentId payment, GatewayReference payer, GatewayReference card, Amount amount) {
        PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
                .setAmount(amount.minor())
                .setCurrency(amount.currency().toLowerCase(Locale.ROOT))
                .setCustomer(payer.value())
                .setPaymentMethod(card.value())
                .addAllowedPaymentMethodType(PaymentIntentCreateParams.AllowedPaymentMethodType.CARD)
                .setCaptureMethod(PaymentIntentCreateParams.CaptureMethod.MANUAL)
                .setConfirm(true)
                .setUseStripeSdk(true)
                .setTransferGroup("trip_payment_" + payment)
                .putMetadata("trip_payment_id", payment.toString())
                .addExpand("latest_charge")
                .build();
        try {
            PaymentIntent intent = stripe.v1().paymentIntents().create(params, idempotent("hold:" + payment));
            if (intent.getAmount() != amount.minor() || !amount.currency().equalsIgnoreCase(intent.getCurrency())) {
                log.error("Hold {} for trip payment {} has another amount than asked", intent.getId(), payment);
                throw new PaymentProviderUnavailableException("Stripe returned a hold with another amount", null);
            }
            return toResult(intent);
        } catch (CardException declined) {
            return declined(declined);
        } catch (StripeException ex) {
            throw unavailable("authorize", ex);
        }
    }

    @Override
    public HoldResult readHold(GatewayReference hold) {
        return toResult(retrieve(hold));
    }

    @Override
    public HoldResult capture(TripPaymentId payment, GatewayReference hold) {
        PaymentIntentCaptureParams params = PaymentIntentCaptureParams.builder().addExpand("latest_charge").build();
        try {
            return toResult(stripe.v1().paymentIntents().capture(hold.value(), params,
                    idempotent("capture:" + payment)));
        } catch (CardException declined) {
            return declined(declined);
        } catch (InvalidRequestException unexpectedState) {
            // Already captured or cancelled (for example by an earlier attempt whose key expired): read what it is.
            log.info("Capture of hold {} refused ({}); reading its state", hold, unexpectedState.getCode());
            return toResult(retrieve(hold));
        } catch (StripeException ex) {
            throw unavailable("capture", ex);
        }
    }

    @Override
    public HoldResult release(TripPaymentId payment, GatewayReference hold) {
        PaymentIntentCancelParams params = PaymentIntentCancelParams.builder()
                .setCancellationReason(PaymentIntentCancelParams.CancellationReason.ABANDONED)
                .addExpand("latest_charge")
                .build();
        try {
            return toResult(stripe.v1().paymentIntents().cancel(hold.value(), params, idempotent("release:" + payment)));
        } catch (InvalidRequestException unexpectedState) {
            log.info("Release of hold {} refused ({}); reading its state", hold, unexpectedState.getCode());
            return toResult(retrieve(hold));
        } catch (StripeException ex) {
            throw unavailable("release", ex);
        }
    }

    /**
     * A damage claim (claims v2): a PaymentIntent charged at once (automatic capture), confirmed with the saved card,
     * in its own transfer group so the host's transfer of it is found next to it.
     */
    @Override
    public HoldResult chargeClaim(ClaimChargeId claim, String idempotencyKey, GatewayReference payer,
                                  GatewayReference card, Amount amount) {
        PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
                .setAmount(amount.minor())
                .setCurrency(amount.currency().toLowerCase(Locale.ROOT))
                .setCustomer(payer.value())
                .setPaymentMethod(card.value())
                .addAllowedPaymentMethodType(PaymentIntentCreateParams.AllowedPaymentMethodType.CARD)
                .setCaptureMethod(PaymentIntentCreateParams.CaptureMethod.AUTOMATIC)
                .setConfirm(true)
                .setUseStripeSdk(true)
                .setDescription("Damage claim")
                .setTransferGroup("claim_" + claim)
                .putMetadata("claim_id", claim.toString())
                .addExpand("latest_charge")
                .build();
        try {
            PaymentIntent intent = stripe.v1().paymentIntents().create(params, idempotent(idempotencyKey));
            if (intent.getAmount() != amount.minor() || !amount.currency().equalsIgnoreCase(intent.getCurrency())) {
                log.error("Charge {} for claim {} has another amount than asked", intent.getId(), claim);
                throw new PaymentProviderUnavailableException("Stripe returned a charge with another amount", null);
            }
            return toResult(intent);
        } catch (CardException declined) {
            return declined(declined);
        } catch (StripeException ex) {
            throw unavailable("charge claim", ex);
        }
    }

    @Override
    public HoldResult chargeClaimOffSession(ClaimChargeId claim, String idempotencyKey, GatewayReference payer,
                                            GatewayReference card, Amount amount) {
        PaymentIntentCreateParams params = PaymentIntentCreateParams.builder()
                .setAmount(amount.minor())
                .setCurrency(amount.currency().toLowerCase(Locale.ROOT))
                .setCustomer(payer.value())
                .setPaymentMethod(card.value())
                .addAllowedPaymentMethodType(PaymentIntentCreateParams.AllowedPaymentMethodType.CARD)
                .setCaptureMethod(PaymentIntentCreateParams.CaptureMethod.AUTOMATIC)
                .setConfirm(true)
                .setOffSession(true)   // merchant-initiated: the card was saved with usage=off_session
                .setDescription("Damage claim (automatic charge)")
                .setTransferGroup("claim_" + claim)
                .putMetadata("claim_id", claim.toString())
                .putMetadata("automatic", "true")
                .addExpand("latest_charge")
                .build();
        try {
            PaymentIntent intent = stripe.v1().paymentIntents().create(params, idempotent(idempotencyKey));
            if (intent.getAmount() != amount.minor() || !amount.currency().equalsIgnoreCase(intent.getCurrency())) {
                log.error("Charge {} for claim {} has another amount than asked", intent.getId(), claim);
                throw new PaymentProviderUnavailableException("Stripe returned a charge with another amount", null);
            }
            HoldResult result = toResult(intent);
            if (result.status() == HoldStatus.ACTION_REQUIRED) {
                return HoldResult.failed(result.hold(), BANK_WANTS_CONFIRMATION);
            }
            return result;
        } catch (CardException declined) {
            if ("authentication_required".equals(declined.getCode())) {
                HoldResult result = declined(declined);
                return HoldResult.failed(result.hold(), BANK_WANTS_CONFIRMATION);
            }
            return declined(declined);
        } catch (StripeException ex) {
            throw unavailable("charge claim off-session", ex);
        }
    }

    /**
     * Extra mileage v1: a PaymentIntent charged at once (automatic capture) with the saved card, in its own transfer
     * group so the host's transfer of it is found next to it. Off-session it is merchant-initiated (the card was saved
     * with {@code usage=off_session}); a bank that wants the renter to confirm fails the try, and the renter pays on the
     * trip page.
     */
    @Override
    public HoldResult chargeMileage(MileageChargeId charge, String idempotencyKey, GatewayReference payer,
                                    GatewayReference card, Amount amount, boolean offSession) {
        PaymentIntentCreateParams.Builder builder = PaymentIntentCreateParams.builder()
                .setAmount(amount.minor())
                .setCurrency(amount.currency().toLowerCase(Locale.ROOT))
                .setCustomer(payer.value())
                .setPaymentMethod(card.value())
                .addAllowedPaymentMethodType(PaymentIntentCreateParams.AllowedPaymentMethodType.CARD)
                .setCaptureMethod(PaymentIntentCreateParams.CaptureMethod.AUTOMATIC)
                .setConfirm(true)
                .setDescription(offSession ? "Extra kilometres (charged at check-out)" : "Extra kilometres")
                .setTransferGroup("mileage_" + charge)
                .putMetadata("mileage_charge_id", charge.toString())
                .addExpand("latest_charge");
        if (offSession) {
            builder.setOffSession(true).putMetadata("automatic", "true");
        } else {
            builder.setUseStripeSdk(true);
        }
        try {
            PaymentIntent intent = stripe.v1().paymentIntents().create(builder.build(), idempotent(idempotencyKey));
            if (intent.getAmount() != amount.minor() || !amount.currency().equalsIgnoreCase(intent.getCurrency())) {
                log.error("Charge {} for mileage {} has another amount than asked", intent.getId(), charge);
                throw new PaymentProviderUnavailableException("Stripe returned a charge with another amount", null);
            }
            HoldResult result = toResult(intent);
            if (offSession && result.status() == HoldStatus.ACTION_REQUIRED) {
                return HoldResult.failed(result.hold(), MILEAGE_BANK_WANTS_CONFIRMATION);
            }
            return result;
        } catch (CardException declined) {
            if (offSession && "authentication_required".equals(declined.getCode())) {
                return HoldResult.failed(declined(declined).hold(), MILEAGE_BANK_WANTS_CONFIRMATION);
            }
            return declined(declined);
        } catch (StripeException ex) {
            throw unavailable("charge mileage", ex);
        }
    }

    @Override
    public RefundResult refundMileage(String idempotencyKey, GatewayReference intent, Amount amount) {
        RefundCreateParams params = RefundCreateParams.builder()
                .setPaymentIntent(intent.value())
                .setAmount(amount.minor())
                .setReason(RefundCreateParams.Reason.REQUESTED_BY_CUSTOMER)
                .putMetadata("mileage_refund", idempotencyKey)
                .build();
        Refund created = call("refund mileage", () -> stripe.v1().refunds().create(params,
                idempotent(idempotencyKey)));
        if (created.getAmount() != amount.minor()) {
            log.error("Refund {} ({}) has another amount than asked", created.getId(), idempotencyKey);
            throw new PaymentProviderUnavailableException("Stripe returned a refund with another amount", null);
        }
        return toResult(created);
    }

    @Override
    public HoldResult cancelClaimCharge(String idempotencyKey, GatewayReference intent) {
        PaymentIntentCancelParams params = PaymentIntentCancelParams.builder()
                .setCancellationReason(PaymentIntentCancelParams.CancellationReason.ABANDONED)
                .addExpand("latest_charge")
                .build();
        try {
            return toResult(stripe.v1().paymentIntents().cancel(intent.value(), params,
                    idempotent("cancel:" + idempotencyKey)));
        } catch (InvalidRequestException unexpectedState) {
            log.info("Cancel of claim charge {} refused ({}); reading its state", intent, unexpectedState.getCode());
            return toResult(retrieve(intent));
        } catch (StripeException ex) {
            throw unavailable("cancel claim charge", ex);
        }
    }

    /**
     * Security deposit v1: a PaymentIntent with manual capture, confirmed with the saved card at once; on-session with
     * {@code use_stripe_sdk} (3-D Secure in the browser), or off-session for a renewal (merchant-initiated, the card
     * was saved with {@code usage=off_session}). Extended authorization (up to 30 days for vehicle rental) is asked for
     * only when {@code app.payments.deposit.extended-authorization} is on (it needs IC+ pricing at Stripe).
     */
    @Override
    public HoldResult holdDeposit(SecurityDepositId deposit, String idempotencyKey, GatewayReference payer,
                                  GatewayReference card, Amount amount, boolean offSession) {
        PaymentIntentCreateParams.Builder builder = PaymentIntentCreateParams.builder()
                .setAmount(amount.minor())
                .setCurrency(amount.currency().toLowerCase(Locale.ROOT))
                .setCustomer(payer.value())
                .setPaymentMethod(card.value())
                .addAllowedPaymentMethodType(PaymentIntentCreateParams.AllowedPaymentMethodType.CARD)
                .setCaptureMethod(PaymentIntentCreateParams.CaptureMethod.MANUAL)
                .setConfirm(true)
                .setDescription("Security deposit")
                .putMetadata("security_deposit_id", deposit.toString())
                .addExpand("latest_charge");
        if (offSession) {
            builder.setOffSession(true).putMetadata("renewal", "true");
        } else {
            builder.setUseStripeSdk(true);
        }
        if (properties.deposit().extendedAuthorization()) {
            builder.setPaymentMethodOptions(PaymentIntentCreateParams.PaymentMethodOptions.builder()
                    .setCard(PaymentIntentCreateParams.PaymentMethodOptions.Card.builder()
                            .setRequestExtendedAuthorization(PaymentIntentCreateParams.PaymentMethodOptions.Card
                                    .RequestExtendedAuthorization.IF_AVAILABLE)
                            .build())
                    .build());
        }
        try {
            PaymentIntent intent = stripe.v1().paymentIntents().create(builder.build(), idempotent(idempotencyKey));
            if (intent.getAmount() != amount.minor() || !amount.currency().equalsIgnoreCase(intent.getCurrency())) {
                log.error("Deposit hold {} for deposit {} has another amount than asked", intent.getId(), deposit);
                throw new PaymentProviderUnavailableException("Stripe returned a hold with another amount", null);
            }
            HoldResult result = toResult(intent);
            if (offSession && result.status() == HoldStatus.ACTION_REQUIRED) {
                return HoldResult.failed(result.hold(), DEPOSIT_NEEDS_RENTER);
            }
            return result;
        } catch (CardException declined) {
            if (offSession && "authentication_required".equals(declined.getCode())) {
                return HoldResult.failed(declined(declined).hold(), DEPOSIT_NEEDS_RENTER);
            }
            return declined(declined);
        } catch (StripeException ex) {
            throw unavailable("hold deposit", ex);
        }
    }

    @Override
    public HoldResult captureDeposit(String idempotencyKey, GatewayReference hold, long amountMinor) {
        PaymentIntentCaptureParams params = PaymentIntentCaptureParams.builder()
                .setAmountToCapture(amountMinor)
                .addExpand("latest_charge")
                .build();
        try {
            return toResult(stripe.v1().paymentIntents().capture(hold.value(), params, idempotent(idempotencyKey)));
        } catch (InvalidRequestException unexpectedState) {
            // Already captured, or the hold expired or was released: read what it is.
            log.info("Capture of deposit hold {} refused ({}); reading its state", hold, unexpectedState.getCode());
            return toResult(retrieve(hold));
        } catch (StripeException ex) {
            throw unavailable("capture deposit", ex);
        }
    }

    @Override
    public HoldResult releaseDeposit(String idempotencyKey, GatewayReference hold) {
        return cancelClaimCharge(idempotencyKey, hold);
    }

    @Override
    public RefundResult refundDeposit(String idempotencyKey, GatewayReference payment, Amount amount) {
        RefundCreateParams params = RefundCreateParams.builder()
                .setPaymentIntent(payment.value())
                .setAmount(amount.minor())
                .setReason(RefundCreateParams.Reason.REQUESTED_BY_CUSTOMER)
                .putMetadata("security_deposit_refund", idempotencyKey)
                .build();
        Refund created = call("refund deposit", () -> stripe.v1().refunds().create(params,
                idempotent(idempotencyKey)));
        if (created.getAmount() != amount.minor()) {
            log.error("Refund {} ({}) has another amount than asked", created.getId(), idempotencyKey);
            throw new PaymentProviderUnavailableException("Stripe returned a refund with another amount", null);
        }
        return toResult(created);
    }

    @Override
    public RefundResult refund(RefundId refund, TripPaymentId payment, GatewayReference hold, Amount amount) {
        RefundCreateParams params = RefundCreateParams.builder()
                .setPaymentIntent(hold.value())
                .setAmount(amount.minor())
                .setReason(RefundCreateParams.Reason.REQUESTED_BY_CUSTOMER)
                .putMetadata("refund_id", refund.toString())
                .putMetadata("trip_payment_id", payment.toString())
                .build();
        Refund created = call("refund", () -> stripe.v1().refunds().create(params, idempotent("refund:" + refund)));
        if (created.getAmount() != amount.minor()) {
            log.error("Refund {} for refund {} has another amount than asked", created.getId(), refund);
            throw new PaymentProviderUnavailableException("Stripe returned a refund with another amount", null);
        }
        return toResult(created);
    }

    @Override
    public RefundResult readRefund(GatewayReference refund) {
        return toResult(call("read refund", () -> stripe.v1().refunds().retrieve(refund.value(),
                RequestOptions.getDefault())));
    }

    private static RefundResult toResult(Refund refund) {
        GatewayReference reference = new GatewayReference(refund.getId());
        return switch (Objects.requireNonNullElse(refund.getStatus(), "")) {
            case "succeeded" -> new RefundResult(reference, RefundOutcome.SUCCEEDED, null);
            case "failed", "canceled" -> new RefundResult(reference, RefundOutcome.FAILED,
                    Objects.requireNonNullElse(refund.getFailureReason(), refund.getStatus()));
            default -> new RefundResult(reference, RefundOutcome.PENDING, null);
        };
    }

    @Override
    public DisputeResult readDispute(GatewayReference dispute) {
        Dispute found = call("read dispute", () -> stripe.v1().disputes().retrieve(dispute.value(),
                RequestOptions.getDefault()));
        Instant respondBy = Objects.isNull(found.getEvidenceDetails())
                || Objects.isNull(found.getEvidenceDetails().getDueBy()) ? null
                : Instant.ofEpochSecond(found.getEvidenceDetails().getDueBy());
        return new DisputeResult(new GatewayReference(found.getId()), new GatewayReference(found.getCharge()),
                found.getAmount(), found.getCurrency().toUpperCase(Locale.ROOT), disputeStatus(found.getStatus()),
                found.getReason(), respondBy);
    }

    /**
     * Stripe's dispute states in ours. An inquiry ({@code warning_*}) holds no money yet but may become a dispute, so
     * it counts as open; an inquiry closed without a dispute is won.
     */
    private static DisputeStatus disputeStatus(String status) {
        return switch (Objects.requireNonNullElse(status, "")) {
            case "won", "warning_closed" -> DisputeStatus.WON;
            case "lost" -> DisputeStatus.LOST;
            default -> DisputeStatus.OPEN;
        };
    }

    private PaymentIntent retrieve(GatewayReference hold) {
        PaymentIntentRetrieveParams params = PaymentIntentRetrieveParams.builder().addExpand("latest_charge").build();
        return call("read hold", () -> stripe.v1().paymentIntents().retrieve(hold.value(), params,
                RequestOptions.getDefault()));
    }

    private static HoldResult toResult(PaymentIntent intent) {
        GatewayReference hold = new GatewayReference(intent.getId());
        return switch (Objects.requireNonNullElse(intent.getStatus(), "")) {
            case "requires_action" -> new HoldResult(hold, HoldStatus.ACTION_REQUIRED, intent.getClientSecret(), null,
                    null);
            case "processing" -> new HoldResult(hold, HoldStatus.PROCESSING, null, null, null);
            case "requires_capture" -> new HoldResult(hold, HoldStatus.AUTHORIZED, null, captureBefore(intent), null);
            case "succeeded" -> new HoldResult(hold, HoldStatus.CAPTURED, null, null, null, charge(intent));
            case "canceled" -> new HoldResult(hold, HoldStatus.CANCELED, null, null, null);
            default -> HoldResult.failed(hold, Optional.ofNullable(intent.getLastPaymentError())
                    .map(StripeError::getMessage).orElse("Your bank didn't confirm this payment"));
        };
    }

    /** The charge of a captured intent: the source of the host's transfer ({@code source_transaction}). */
    private static GatewayReference charge(PaymentIntent intent) {
        return Optional.ofNullable(intent.getLatestCharge()).map(GatewayReference::new).orElse(null);
    }

    /** Until when Stripe can capture the hold (the card network's limit), or 7 days if Stripe does not say. */
    private static Instant captureBefore(PaymentIntent intent) {
        return Optional.ofNullable(intent.getLatestChargeObject())
                .map(Charge::getPaymentMethodDetails)
                .map(Charge.PaymentMethodDetails::getCard)
                .map(Charge.PaymentMethodDetails.Card::getCaptureBefore)
                .map(Instant::ofEpochSecond)
                .orElseGet(() -> Instant.now().plus(DEFAULT_HOLD_LIFETIME));
    }

    /** A card error: Stripe's message is meant for the customer and carries no card data. */
    private static final String DEPOSIT_NEEDS_RENTER =
            "Your bank wants you to confirm the deposit yourself. Renew it on the trip page.";

    private static final String MILEAGE_BANK_WANTS_CONFIRMATION =
            "Your bank wants you to confirm this payment yourself. Pay it on the trip's page.";
    private static final String BANK_WANTS_CONFIRMATION =
            "Your bank wants you to confirm this payment yourself. Pay it in the Resolution centre.";

    private static HoldResult declined(CardException declined) {
        StripeError error = declined.getStripeError();
        String intentId = Optional.ofNullable(error).map(StripeError::getPaymentIntent).map(PaymentIntent::getId)
                .orElse(null);
        log.info("Card declined: code {}, decline code {}, hold {}, request {}", declined.getCode(),
                declined.getDeclineCode(), intentId, declined.getRequestId());
        String reason = Optional.ofNullable(error).map(StripeError::getMessage).orElse("Your card was declined");
        return HoldResult.failed(Objects.isNull(intentId) ? null : new GatewayReference(intentId), reason);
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
            case "charge.dispute.created", "charge.dispute.updated", "charge.dispute.closed",
                 "charge.dispute.funds_withdrawn", "charge.dispute.funds_reinstated" -> GatewayEventKind.DISPUTE_CHANGED;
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
