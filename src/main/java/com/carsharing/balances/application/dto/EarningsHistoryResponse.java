package com.carsharing.balances.application.dto;

import java.util.List;
import java.util.UUID;

/**
 * What the host earned (their share after the platform fee and refunds), by the month of each trip's pick-up day and
 * by car (host dashboard v1).
 *
 * @param months    one per calendar month, oldest first; the current one to date
 * @param cars      cars that earned in the window, highest first
 * @param thisMonth earned in the current month so far
 * @param lastMonth earned in the previous month
 */
public record EarningsHistoryResponse(String currency, List<Month> months, List<Car> cars, AmountResponse thisMonth,
                                      AmountResponse lastMonth) {

    /** @param month {@code yyyy-MM}; {@code trips}: trips that earned something */
    public record Month(String month, AmountResponse earned, long trips) {
    }

    public record Car(UUID listingId, String carName, AmountResponse earned, long trips) {
    }
}
