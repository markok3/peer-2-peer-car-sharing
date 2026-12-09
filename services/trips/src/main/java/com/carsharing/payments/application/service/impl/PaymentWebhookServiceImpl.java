package com.carsharing.payments.application.service.impl;

import com.carsharing.payments.application.port.GatewayEvent;
import com.carsharing.payments.application.port.IPaymentGateway;
import com.carsharing.payments.application.service.IPaymentWebhookService;
import com.carsharing.payments.application.service.IClaimChargeService;
import com.carsharing.payments.application.service.IMileageChargeService;
import com.carsharing.payments.application.service.ISecurityDepositService;
import com.carsharing.payments.application.service.ITripPaymentService;
import com.carsharing.payments.domain.model.ProcessedGatewayEvent;
import com.carsharing.payments.domain.repository.ProcessedGatewayEventRepository;
import java.time.Clock;
import java.util.Map;
import java.util.Objects;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Verifies the provider's signature (in the adapter), skips events already handled, applies the rest and records the
 * event id in the same transaction. If applying fails, nothing is recorded and the provider retries later.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class PaymentWebhookServiceImpl implements IPaymentWebhookService {

    private static final Logger log = LoggerFactory.getLogger(PaymentWebhookServiceImpl.class);

    private final IPaymentGateway gateway;
    private final ProcessedGatewayEventRepository processedEvents;
    private final ITripPaymentService tripPayments;
    private final IClaimChargeService claimCharges;
    private final ISecurityDepositService deposits;
    private final IMileageChargeService mileageCharges;
    private final Clock clock;

    @Override
    public void receive(Map<String, String> headers, String body) {
        GatewayEvent event = gateway.readWebhook(headers, body);
        if (processedEvents.existsById(event.id())) {
            log.info("Payment event {} ({}) already handled", event.id(), event.type());
            return;
        }
        apply(event);
        processedEvents.save(ProcessedGatewayEvent.of(event.id(), event.type(), clock.instant()));
    }

    /**
     * Hold, charge and refund events update the trip payment from the provider's current state (never from the event
     * body); so do disputes, which stop the host's payouts until the bank decides.
     */
    private void apply(GatewayEvent event) {
        log.info("Payment event {} ({}): {}", event.id(), event.type(), event.kind());
        switch (event.kind()) {
            case HOLD_SUCCEEDED, HOLD_FAILED, HOLD_CANCELED, CHARGE_SUCCEEDED -> {
                // A claim charge (claims v2) or else a trip payment's hold.
                // A security deposit's hold (security deposit v1), a claim charge (claims v2) or a trip payment's hold.
                // Or a charge for extra kilometres (extra mileage v1).
                if (Objects.nonNull(event.reference()) && !deposits.refreshFromProvider(event.reference())
                        && !claimCharges.refreshFromProvider(event.reference())
                        && !mileageCharges.refreshFromProvider(event.reference())) {
                    tripPayments.refreshFromProvider(event.reference());
                }
            }
            case REFUND_UPDATED -> {
                if (Objects.nonNull(event.reference()) && !deposits.refreshRefundFromProvider(event.reference())
                        && !mileageCharges.refreshRefundFromProvider(event.reference())) {
                    tripPayments.refreshRefundFromProvider(event.reference());
                }
            }
            case DISPUTE_CHANGED -> {
                if (Objects.nonNull(event.reference())) {
                    tripPayments.refreshDisputeFromProvider(event.reference());
                }
            }
            case IGNORED -> {
                // verified, nothing to do
            }
        }
    }
}
