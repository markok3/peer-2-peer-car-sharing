package com.carsharing.balances.application.port;

import java.time.Instant;
import java.util.List;

/**
 * The payment provider's own records of the platform's balance, which the daily reconciliation compares with the
 * ledger. Adapters: {@code FakeProviderStatement} (no records: only balances are checked) and
 * {@code StripeProviderStatement} (Stripe's balance transactions); chosen by {@code app.balances.gateway}. Read only.
 */
public interface IProviderStatement {

    /** {@code fake} or {@code stripe}. */
    String provider();

    /** Whether the provider keeps records to compare with (the fake one doesn't). */
    boolean hasRecords();

    /**
     * The records made in {@code [from, to)}, oldest first. Failures to reach the provider are
     * {@link PayoutProviderUnavailableException}.
     */
    List<StatementLine> lines(Instant from, Instant to);
}
