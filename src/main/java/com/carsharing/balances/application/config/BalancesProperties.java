package com.carsharing.balances.application.config;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * {@code app.balances.*} (see application.yml).
 *
 * @param releaseAfter the dispute window: a host's earning is released this long after the trip ended or was
 *                     cancelled (payments plan v3, section 4.3)
 * @param currency     the currency balances are shown in when a host has none yet (Payments' settlement currency)
 */
@ConfigurationProperties("app.balances")
public record BalancesProperties(
        @DefaultValue("P3D") Duration releaseAfter,
        @DefaultValue("EUR") String currency
) {
}
