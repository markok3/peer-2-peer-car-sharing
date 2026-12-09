package com.carsharing.balances.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.Currency;
import java.util.UUID;

/** A host's balance in one currency. */
@Embeddable
public record HostBalanceId(@Column(name = "host_id") UUID hostId, @Column(name = "currency") String currency)
        implements Serializable {

    public HostBalanceId {
        Guard.notNull(hostId, "hostId");
        currency = Currency.getInstance(Guard.notBlank(currency, "currency")).getCurrencyCode();
    }

    public static HostBalanceId of(HostId host, String currency) {
        return new HostBalanceId(host.value(), currency);
    }

    @Override
    public String toString() {
        return hostId + "/" + currency;
    }
}
