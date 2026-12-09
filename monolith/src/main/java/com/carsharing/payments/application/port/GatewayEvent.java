package com.carsharing.payments.application.port;

import com.carsharing.payments.application.enums.GatewayEventKind;

/**
 * A verified webhook event, in our words.
 *
 * @param id        the provider's event id (deduplication)
 * @param type      the provider's event type, for logs only
 * @param kind      what it means for Payments
 * @param reference the provider object it is about (re-read from the provider before acting on it)
 */
public record GatewayEvent(String id, String type, GatewayEventKind kind, String reference) {
}
