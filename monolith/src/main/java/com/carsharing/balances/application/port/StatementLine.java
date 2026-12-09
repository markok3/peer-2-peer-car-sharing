package com.carsharing.balances.application.port;

import java.time.Instant;

/**
 * One record of the payment provider's balance, in our words.
 *
 * @param reference   the provider's id of the record
 * @param source      the provider object it is about (charge, refund, transfer, dispute), or {@code null}
 * @param category    the provider's reporting category, for example {@code charge}
 * @param amountMinor signed from the platform's side: money in positive, money out negative
 * @param feeMinor    what the provider kept on top
 */
public record StatementLine(String reference, String source, String category, long amountMinor, long feeMinor,
                            String currency, Instant occurredAt) {
}
