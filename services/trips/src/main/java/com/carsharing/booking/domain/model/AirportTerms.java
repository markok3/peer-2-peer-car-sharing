package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.Money;
import java.math.BigDecimal;

/**
 * Booking's copy of an airport the host hands the car over at (delivery v1, from Listing's events), kept in the car's
 * calendar as JSONB. The fee is stored as amount and currency; {@link #fee()} gives it as Money.
 *
 * @param code         IATA code
 * @param handover     MEET_AT_ARRIVALS or AIRPORT_CAR_PARK
 * @param instructions the host's instructions for the renter, may be {@code null}
 */
public record AirportTerms(String code, String name, double latitude, double longitude, BigDecimal feeAmount,
                           String feeCurrency, String handover, String instructions) {

    public AirportTerms {
        Guard.notBlank(code, "code");
        Guard.notBlank(name, "name");
        Guard.notNull(feeAmount, "feeAmount");
        Guard.notBlank(feeCurrency, "feeCurrency");
        Guard.notBlank(handover, "handover");
    }

    public static AirportTerms of(String code, String name, double latitude, double longitude, Money fee,
                                  String handover, String instructions) {
        return new AirportTerms(code, name, latitude, longitude, fee.amount(), fee.currency(), handover,
                instructions);
    }

    /** Not a record component, so the JSON mapping never stores it. */
    public Money fee() {
        return Money.of(feeAmount, feeCurrency);
    }
}
