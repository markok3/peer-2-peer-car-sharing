package com.carsharing.listing.domain.model;

import com.carsharing.listing.domain.enums.Airport;
import com.carsharing.listing.domain.enums.AirportHandover;
import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.Money;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * The host hands the car over at an airport and takes it back there (delivery v1), for a fee of their own (it covers
 * the airport's parking and their time, so it is never free by trip length). Kept inside the listing as JSONB; the fee
 * is stored as amount and currency (a {@link Money} would not read back from JSON), {@link #fee()} gives it as Money.
 *
 * @param instructions where to meet or where the car is parked and how to get the key; shown once the trip is booked
 */
public record AirportDelivery(Airport airport, BigDecimal feeAmount, String feeCurrency, AirportHandover handover,
                              String instructions) {

    public static final int MAX_INSTRUCTIONS = 500;

    public AirportDelivery {
        Guard.notNull(airport, "airport");
        Guard.notNull(handover, "handover");
        Money valid = Money.of(Guard.notNull(feeAmount, "fee"), Guard.notBlank(feeCurrency, "fee currency"));
        feeAmount = valid.amount();
        feeCurrency = valid.currency();
        instructions = Objects.isNull(instructions) || instructions.isBlank() ? null : instructions.strip();
        Guard.isTrue(Objects.isNull(instructions) || instructions.length() <= MAX_INSTRUCTIONS,
                "airport instructions must be at most " + MAX_INSTRUCTIONS + " characters");
    }

    public static AirportDelivery of(Airport airport, Money fee, AirportHandover handover, String instructions) {
        Guard.notNull(fee, "fee");
        return new AirportDelivery(airport, fee.amount(), fee.currency(), handover, instructions);
    }

    /** Not a record component, so the JSON mapping never stores it. */
    public Money fee() {
        return Money.of(feeAmount, feeCurrency);
    }
}
