package com.carsharing.balances.infrastructure.gateway.fake;

import com.carsharing.balances.application.port.IProviderStatement;
import com.carsharing.balances.application.port.StatementLine;
import java.time.Instant;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/** Local development without a provider: there are no provider records, so only balances are reconciled. */
@Component
@ConditionalOnProperty(name = "app.balances.gateway", havingValue = "fake", matchIfMissing = true)
public class FakeProviderStatement implements IProviderStatement {

    @Override
    public String provider() {
        return "fake";
    }

    @Override
    public boolean hasRecords() {
        return false;
    }

    @Override
    public List<StatementLine> lines(Instant from, Instant to) {
        return List.of();
    }
}
