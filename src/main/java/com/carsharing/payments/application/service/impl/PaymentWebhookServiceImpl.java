package com.carsharing.payments.application.service.impl;

import com.carsharing.payments.application.port.GatewayEvent;
import com.carsharing.payments.application.port.IPaymentGateway;
import com.carsharing.payments.application.service.IPaymentWebhookService;
import com.carsharing.payments.domain.model.ProcessedGatewayEvent;
import com.carsharing.payments.domain.repository.ProcessedGatewayEventRepository;
import java.time.Clock;
import java.util.Map;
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

    /** Trip payments (slice 2) act on holds, charges and refunds; until then every verified event is only logged. */
    private void apply(GatewayEvent event) {
        log.info("Payment event {} ({}): {}", event.id(), event.type(), event.kind());
    }
}
