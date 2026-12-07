package com.carsharing.payments.application.port;

import com.carsharing.payments.domain.model.CardDetails;
import com.carsharing.payments.domain.model.GatewayReference;

/** A card the provider confirmed for a payer: the card at the provider and what we may know about it. */
public record ConfirmedCard(GatewayReference card, CardDetails details) {
}
