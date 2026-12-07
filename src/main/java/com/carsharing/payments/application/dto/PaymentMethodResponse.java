package com.carsharing.payments.application.dto;

import java.util.UUID;

/**
 * A saved card, as the renter sees it. Brand in lower case ({@code visa}, {@code mastercard}, ...).
 *
 * @param canRemove            false while the card pays for a trip that is not settled
 * @param removalBlockedReason why it can't be removed, or {@code null}
 */
public record PaymentMethodResponse(
        UUID id,
        String brand,
        String last4,
        int expMonth,
        int expYear,
        String holderName,
        boolean isDefault,
        boolean canRemove,
        String removalBlockedReason
) {

    public static final String IN_OPEN_PAYMENT = "This card pays for a trip that isn't finished yet.";
}
