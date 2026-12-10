package com.carsharing.shared.infrastructure.observability;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.DistributionSummary;
import io.micrometer.core.instrument.MeterRegistry;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Currency;
import java.util.Locale;
import java.util.Objects;

/**
 * Business metrics (migration step 12 v6). Each module has a small metrics listener in {@code infrastructure/metrics}
 * that counts its own domain events through this class; Prometheus scrapes them from {@code /actuator/prometheus} and
 * the Grafana dashboard "Carsharing / Business" shows them.
 * <ul>
 *   <li>Meters are named {@code carsharing.<thing>}; one meter always carries the same tag keys (Prometheus needs
 *       that), so a tag that does not apply gets the value {@code none}.</li>
 *   <li>Amounts are counted in the currency's main unit (euros, not cents), tagged with the currency.</li>
 *   <li>Tag values are lower case and must come from a small fixed set (an event name, an enum): never ids or
 *       free text.</li>
 * </ul>
 * Purely technical: it knows nothing about bookings or payments.
 */
@Component
@RequiredArgsConstructor
public class BusinessMetrics {

    public static final String NONE = "none";

    private final MeterRegistry registry;

    /** Creates the counter with 0, so a dashboard shows 0 instead of "No data" before the first event. */
    public void start(String name, String... tags) {
        Counter.builder(name).tags(tags).register(registry);
    }

    public void count(String name, String... tags) {
        Counter.builder(name).tags(tags).register(registry).increment();
    }

    /** Adds an amount given in minor units (cents) to the counter {@code name}, tagged with its currency. */
    public void amountMinor(String name, long amountMinor, String currency, String... tags) {
        amount(name, BigDecimal.valueOf(amountMinor).movePointLeft(fractionDigits(currency)), currency, tags);
    }

    public void amount(String name, BigDecimal amount, String currency, String... tags) {
        if (Objects.isNull(amount)) {
            return;
        }
        Counter.builder(name).tags(tags).tag("currency", currencyTag(currency)).register(registry)
                .increment(amount.doubleValue());
    }

    /** Records one value (kilometres, days) in the distribution {@code name}. */
    public void record(String name, String baseUnit, double value, String... tags) {
        DistributionSummary.builder(name).baseUnit(baseUnit).tags(tags).register(registry).record(value);
    }

    /** A tag value from an enum name or a code: lower case, {@code none} when missing. */
    public static String tag(Object value) {
        if (Objects.isNull(value) || value.toString().isBlank()) {
            return NONE;
        }
        return value.toString().trim().toLowerCase(Locale.ROOT);
    }

    private static String currencyTag(String currency) {
        return Objects.isNull(currency) || currency.isBlank() ? "unknown" : currency.toUpperCase(Locale.ROOT);
    }

    private static int fractionDigits(String currency) {
        try {
            return Math.max(Currency.getInstance(currencyTag(currency)).getDefaultFractionDigits(), 0);
        } catch (IllegalArgumentException unknownCurrency) {
            return 2;
        }
    }
}
