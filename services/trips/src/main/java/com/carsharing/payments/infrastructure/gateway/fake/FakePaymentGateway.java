package com.carsharing.payments.infrastructure.gateway.fake;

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
import com.carsharing.payments.application.port.RefundResult;
import com.carsharing.payments.domain.model.Amount;
import com.carsharing.payments.domain.model.CardDetails;
import com.carsharing.payments.domain.model.ClaimChargeId;
import com.carsharing.payments.domain.model.GatewayReference;
import com.carsharing.payments.domain.model.MileageChargeId;
import com.carsharing.payments.domain.model.RefundId;
import com.carsharing.payments.domain.model.RenterId;
import com.carsharing.payments.domain.model.SecurityDepositId;
import com.carsharing.payments.domain.model.TripPaymentId;
import java.time.Duration;
import java.time.Instant;
import java.time.YearMonth;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Local development without a provider ({@code app.payments.gateway=fake}, the default). No network: the frontend's
 * fake card fields confirm every setup except the declined test number, and every confirmed setup becomes a test
 * Visa ending in 4242. Like the real adapter it only completes setups it opened, for the payer it opened them for.
 * Holds are always authorized at once (no 3-D Secure) and are kept in memory; after a restart an unknown hold counts
 * as authorized. Refunds succeed at once. Sends no webhooks, so every webhook request is refused.
 */
@Component
@ConditionalOnProperty(name = "app.payments.gateway", havingValue = "fake", matchIfMissing = true)
public class FakePaymentGateway implements IPaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(FakePaymentGateway.class);

    /** Open setups: setup id → payer. In memory: a restart forgets setups that were never completed. */
    private final Map<String, GatewayReference> openSetups = new ConcurrentHashMap<>();

    /** Holds: hold id → state. */
    private final Map<String, HoldStatus> holds = new ConcurrentHashMap<>();

    public FakePaymentGateway() {
        log.warn("Payments use the FAKE gateway: no money moves. Set app.payments.gateway=stripe for Stripe test mode.");
    }

    @Override
    public String provider() {
        return "fake";
    }

    @Override
    public GatewayReference openPayer(RenterId renterId) {
        return new GatewayReference("fake_payer_" + renterId.value());
    }

    @Override
    public CardSetup startCardSetup(GatewayReference payer, RenterId renterId, UUID attemptId) {
        String setupId = "fake_setup_" + attemptId;
        openSetups.put(setupId, payer);
        return new CardSetup(setupId, "fake_secret_" + UUID.randomUUID());
    }

    @Override
    public ConfirmedCard completeCardSetup(GatewayReference payer, String setupId) {
        GatewayReference owner = openSetups.remove(setupId);
        if (Objects.isNull(owner) || !owner.equals(payer)) {
            throw new CardSetupNotConfirmedException("This card wasn't confirmed. Please add it again.");
        }
        YearMonth expiry = YearMonth.now().plusYears(3);
        CardDetails details = new CardDetails("visa", "4242", expiry.getMonthValue(), expiry.getYear(),
                "fake_fp_" + UUID.randomUUID(), null);
        return new ConfirmedCard(new GatewayReference("fake_card_" + UUID.randomUUID()), details);
    }

    @Override
    public void forgetCard(GatewayReference card) {
        // nothing to forget
    }

    @Override
    public HoldResult authorize(TripPaymentId payment, GatewayReference payer, GatewayReference card, Amount amount) {
        String hold = "fake_hold_" + payment;
        holds.putIfAbsent(hold, HoldStatus.AUTHORIZED);
        return result(hold);
    }

    @Override
    public HoldResult readHold(GatewayReference hold) {
        return result(hold.value());
    }

    @Override
    public HoldResult capture(TripPaymentId payment, GatewayReference hold) {
        holds.compute(hold.value(), (id, status) -> status == HoldStatus.CANCELED ? status : HoldStatus.CAPTURED);
        return result(hold.value());
    }

    @Override
    public HoldResult release(TripPaymentId payment, GatewayReference hold) {
        holds.compute(hold.value(), (id, status) -> status == HoldStatus.CAPTURED ? status : HoldStatus.CANCELED);
        return result(hold.value());
    }

    /** Every claim charge is paid at once (claims v2). */
    @Override
    public HoldResult chargeClaim(ClaimChargeId claim, String idempotencyKey, GatewayReference payer,
                                  GatewayReference card, Amount amount) {
        String intent = "fake_claim_" + idempotencyKey.replace(':', '_');
        holds.putIfAbsent(intent, HoldStatus.CAPTURED);
        return result(intent);
    }

    /** Every automatic charge succeeds at once. */
    @Override
    public HoldResult chargeClaimOffSession(ClaimChargeId claim, String idempotencyKey, GatewayReference payer,
                                            GatewayReference card, Amount amount) {
        return chargeClaim(claim, idempotencyKey, payer, card, amount);
    }

    @Override
    public HoldResult cancelClaimCharge(String idempotencyKey, GatewayReference intent) {
        holds.compute(intent.value(), (id, status) -> status == HoldStatus.CAPTURED ? status : HoldStatus.CANCELED);
        return result(intent.value());
    }

    /** Every mileage charge is paid at once (extra mileage v1). */
    @Override
    public HoldResult chargeMileage(MileageChargeId charge, String idempotencyKey, GatewayReference payer,
                                    GatewayReference card, Amount amount, boolean offSession) {
        String intent = "fake_mileage_" + idempotencyKey.replace(':', '_');
        holds.putIfAbsent(intent, HoldStatus.CAPTURED);
        return result(intent);
    }

    @Override
    public RefundResult refundMileage(String idempotencyKey, GatewayReference intent, Amount amount) {
        return new RefundResult(new GatewayReference("fake_refund_" + idempotencyKey.replace(':', '_')),
                RefundOutcome.SUCCEEDED, null);
    }

    /** Every deposit hold is authorized at once (security deposit v1). */
    @Override
    public HoldResult holdDeposit(SecurityDepositId deposit, String idempotencyKey, GatewayReference payer,
                                  GatewayReference card, Amount amount, boolean offSession) {
        String hold = "fake_deposit_" + idempotencyKey.replace(':', '_');
        holds.putIfAbsent(hold, HoldStatus.AUTHORIZED);
        return result(hold);
    }

    @Override
    public HoldResult captureDeposit(String idempotencyKey, GatewayReference hold, long amountMinor) {
        return capture(null, hold);
    }

    @Override
    public HoldResult releaseDeposit(String idempotencyKey, GatewayReference hold) {
        return release(null, hold);
    }

    @Override
    public RefundResult refundDeposit(String idempotencyKey, GatewayReference payment, Amount amount) {
        return new RefundResult(new GatewayReference("fake_refund_" + idempotencyKey.replace(':', '_')),
                RefundOutcome.SUCCEEDED, null);
    }

    /** Every refund succeeds at once. */
    @Override
    public RefundResult refund(RefundId refund, TripPaymentId payment, GatewayReference hold, Amount amount) {
        return new RefundResult(new GatewayReference("fake_refund_" + refund), RefundOutcome.SUCCEEDED, null);
    }

    @Override
    public RefundResult readRefund(GatewayReference refund) {
        return new RefundResult(refund, RefundOutcome.SUCCEEDED, null);
    }

    private HoldResult result(String hold) {
        // A restart forgets the holds; a claim or mileage charge is always paid at once.
        HoldStatus status = holds.getOrDefault(hold,
                hold.startsWith("fake_claim_") || hold.startsWith("fake_mileage_") ? HoldStatus.CAPTURED : HoldStatus.AUTHORIZED);
        Instant expiresAt = status == HoldStatus.AUTHORIZED ? Instant.now().plus(Duration.ofDays(7)) : null;
        GatewayReference charge = status == HoldStatus.CAPTURED ? new GatewayReference("fake_charge_" + hold) : null;
        return new HoldResult(new GatewayReference(hold), status, null, expiresAt, null, charge);
    }

    @Override
    public DisputeResult readDispute(GatewayReference dispute) {
        throw new IllegalStateException("the fake payment gateway has no disputes");
    }

    @Override
    public GatewayEvent readWebhook(Map<String, String> headers, String body) {
        throw new InvalidWebhookException("the fake payment gateway sends no webhooks");
    }
}
