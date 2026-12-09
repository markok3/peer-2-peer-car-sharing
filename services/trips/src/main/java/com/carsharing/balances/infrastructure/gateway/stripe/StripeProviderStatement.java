package com.carsharing.balances.infrastructure.gateway.stripe;

import com.carsharing.balances.application.config.BalancesProperties;
import com.carsharing.balances.application.port.IProviderStatement;
import com.carsharing.balances.application.port.PayoutProviderUnavailableException;
import com.carsharing.balances.application.port.StatementLine;
import com.stripe.StripeClient;
import com.stripe.exception.StripeException;
import com.stripe.model.BalanceTransaction;
import com.stripe.net.RequestOptions;
import com.stripe.param.BalanceTransactionListParams;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Stripe's balance transactions of the platform account, read only (the restricted key needs "Balance transactions:
 * read"). {@code reporting_category} and {@code source} (the charge, refund, transfer or dispute id) are what the
 * reconciliation matches the ledger with.
 */
@Component
@ConditionalOnProperty(name = "app.balances.gateway", havingValue = "stripe")
public class StripeProviderStatement implements IProviderStatement {

    private static final Logger log = LoggerFactory.getLogger(StripeProviderStatement.class);

    private final StripeClient stripe;

    public StripeProviderStatement(BalancesProperties properties) {
        this.stripe = StripeKeys.client(properties);
    }

    @Override
    public String provider() {
        return "stripe";
    }

    @Override
    public boolean hasRecords() {
        return true;
    }

    @Override
    public List<StatementLine> lines(Instant from, Instant to) {
        BalanceTransactionListParams params = BalanceTransactionListParams.builder()
                .setCreated(BalanceTransactionListParams.Created.builder()
                        .setGte(from.getEpochSecond())
                        .setLt(to.getEpochSecond())
                        .build())
                .setLimit(100L)
                .build();
        List<StatementLine> lines = new ArrayList<>();
        try {
            for (BalanceTransaction transaction : stripe.v1().balanceTransactions()
                    .list(params, RequestOptions.getDefault()).autoPagingIterable()) {
                lines.add(new StatementLine(transaction.getId(), transaction.getSource(),
                        Objects.requireNonNullElse(transaction.getReportingCategory(), transaction.getType()),
                        Objects.requireNonNullElse(transaction.getAmount(), 0L),
                        Objects.requireNonNullElse(transaction.getFee(), 0L), transaction.getCurrency(),
                        Instant.ofEpochSecond(transaction.getCreated())));
            }
        } catch (StripeException ex) {
            log.error("Stripe call 'list balance transactions' failed: status {}, code {}, request {}",
                    ex.getStatusCode(), ex.getCode(), ex.getRequestId());
            throw new PayoutProviderUnavailableException("Stripe call 'list balance transactions' failed", ex);
        }
        lines.sort(Comparator.comparing(StatementLine::occurredAt));
        return lines;
    }
}
