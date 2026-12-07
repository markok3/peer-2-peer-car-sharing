package com.carsharing.payments.infrastructure.gateway.fake;

import com.carsharing.payments.application.port.CardSetup;
import com.carsharing.payments.application.port.CardSetupNotConfirmedException;
import com.carsharing.payments.application.port.ConfirmedCard;
import com.carsharing.payments.application.port.GatewayEvent;
import com.carsharing.payments.application.port.IPaymentGateway;
import com.carsharing.payments.application.port.InvalidWebhookException;
import com.carsharing.payments.domain.model.CardDetails;
import com.carsharing.payments.domain.model.GatewayReference;
import com.carsharing.payments.domain.model.RenterId;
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
 * Sends no webhooks, so every webhook request is refused.
 */
@Component
@ConditionalOnProperty(name = "app.payments.gateway", havingValue = "fake", matchIfMissing = true)
public class FakePaymentGateway implements IPaymentGateway {

    private static final Logger log = LoggerFactory.getLogger(FakePaymentGateway.class);

    /** Open setups: setup id → payer. In memory: a restart forgets setups that were never completed. */
    private final Map<String, GatewayReference> openSetups = new ConcurrentHashMap<>();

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
    public GatewayEvent readWebhook(Map<String, String> headers, String body) {
        throw new InvalidWebhookException("the fake payment gateway sends no webhooks");
    }
}
