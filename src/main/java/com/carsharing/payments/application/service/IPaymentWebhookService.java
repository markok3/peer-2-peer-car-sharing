package com.carsharing.payments.application.service;

import java.util.Map;

/** Events the payment provider posts to {@code /api/v1/webhooks/payments}. */
public interface IPaymentWebhookService {

    /**
     * Verifies, deduplicates and applies one event.
     *
     * @param headers request headers, names in lower case
     * @param body    the raw body (the signature covers it byte for byte)
     */
    void receive(Map<String, String> headers, String body);
}
