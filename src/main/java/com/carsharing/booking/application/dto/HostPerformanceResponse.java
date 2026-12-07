package com.carsharing.booking.application.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * How the host's car sharing went: Booking's part of the host portal's Performance tab and the Dashboard's headline
 * (host dashboard v1). Definitions in {@code docs/host-portal/host-dashboard-v1-research-and-plan.md}, section 5.
 * Rates are fractions (0.93 = 93 %) and {@code null} when there is nothing to count.
 *
 * @param from       first day counted
 * @param to         the day after the last one counted (tomorrow)
 * @param currency   currency of the booking values, {@code null} before the first trip
 * @param months     one per calendar month, oldest first; the current one to date
 * @param cars       one per car, over the whole window, most booked first
 * @param last30Days utilization of all the host's cars over the last 30 days
 */
public record HostPerformanceResponse(LocalDate from, LocalDate to, String currency, List<Month> months,
                                      List<Car> cars, Trips trips, Reliability reliability, Utilization last30Days) {

    /** Booked ÷ bookable days, at most 1. */
    public record Utilization(long bookedDays, long bookableDays, Double rate) {
    }

    /** @param month {@code yyyy-MM} */
    public record Month(String month, long tripsStarted, Utilization utilization, BigDecimal bookingValue) {
    }

    /** @param bookable false while the car is paused or delisted */
    public record Car(UUID listingId, String carName, String thumbnailUrl, boolean bookable, long tripsStarted,
                      long tripsCompleted, Utilization utilization, BigDecimal bookingValue,
                      BigDecimal averageDailyRate) {
    }

    /** Pick-ups in the window, except {@code inProgress} and {@code upcoming}, which are as they are now. */
    public record Trips(long completed, long inProgress, long upcoming, long cancelledByHost, long cancelledByRenter,
                        long declined, long expired) {
    }

    /** The last 365 days, from {@code since}. */
    public record Reliability(LocalDate since, long requests, long accepted, long declined, long expired,
                              Double acceptanceRate, Double responseRate, Long medianResponseMinutes,
                              long confirmedBookings, long hostCancellations, Double cancellationRate) {
    }
}
