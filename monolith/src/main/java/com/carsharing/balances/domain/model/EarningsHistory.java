package com.carsharing.balances.domain.model;

import com.carsharing.shared.domain.Guard;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Value object: what a host earned month by month and car by car (host dashboard v1,
 * {@code docs/host-portal/host-dashboard-v1-research-and-plan.md}, section 5).
 * <p>
 * Earned = the host's share of a trip after the platform fee and refunds ({@link HostEarning#remainingNetMinor()}),
 * counted in the month of the trip's pick-up day, up to today. A trip earns once something of it is left; fully
 * refunded trips earn nothing and are not counted. Only earnings in the host's currency count.
 *
 * @param months         one per calendar month of the window, oldest first; the current one to date
 * @param cars           one per car that earned in the window, highest first
 * @param thisMonthMinor earned in the current month so far
 * @param lastMonthMinor earned in the previous month (also when it is outside the window)
 */
public record EarningsHistory(String currency, List<MonthEarnings> months, List<CarEarnings> cars,
                              long thisMonthMinor, long lastMonthMinor) {

    /** Longest window the host can ask for. */
    public static final int MAX_MONTHS = 24;

    public record MonthEarnings(YearMonth month, long earnedMinor, long trips) {
    }

    /** @param carName the car as the renter booked it; {@code null} on old trips */
    public record CarEarnings(UUID listingId, String carName, long earnedMinor, long trips) {
    }

    public EarningsHistory {
        Guard.notBlank(currency, "currency");
        months = List.copyOf(months);
        cars = List.copyOf(cars);
    }

    /** The first day whose trips this history needs: the start of the window, or of last month if that is earlier. */
    public static LocalDate firstDayNeeded(int months, LocalDate today) {
        YearMonth current = YearMonth.from(today);
        return current.minusMonths(Math.max(months - 1L, 1L)).atDay(1);
    }

    /**
     * @param earnings the host's earnings with a pick-up day from {@link #firstDayNeeded} on
     * @param currency the host's currency
     * @param months   1 to {@link #MAX_MONTHS} calendar months, the current one included
     */
    public static EarningsHistory of(List<HostEarning> earnings, String currency, int months, LocalDate today) {
        Guard.isTrue(months >= 1 && months <= MAX_MONTHS, "months must be between 1 and " + MAX_MONTHS);
        YearMonth current = YearMonth.from(today);
        YearMonth first = current.minusMonths(months - 1L);
        List<HostEarning> counted = earnings.stream()
                .filter(earning -> currency.equals(earning.getCurrency()))
                .filter(earning -> Objects.nonNull(earning.getTripStart()) && !earning.getTripStart().isAfter(today))
                .toList();
        Map<YearMonth, List<HostEarning>> byMonth = counted.stream()
                .collect(Collectors.groupingBy(earning -> YearMonth.from(earning.getTripStart())));

        List<MonthEarnings> monthly = Stream.iterate(first, month -> !month.isAfter(current),
                        month -> month.plusMonths(1))
                .map(month -> {
                    List<HostEarning> ofMonth = byMonth.getOrDefault(month, List.of());
                    return new MonthEarnings(month, earned(ofMonth), trips(ofMonth));
                })
                .toList();

        List<CarEarnings> byCar = counted.stream()
                .filter(earning -> !YearMonth.from(earning.getTripStart()).isBefore(first))
                .filter(earning -> Objects.nonNull(earning.getListingId()))
                .collect(Collectors.groupingBy(HostEarning::getListingId))
                .entrySet().stream()
                .map(entry -> new CarEarnings(entry.getKey(), carName(entry.getValue()), earned(entry.getValue()),
                        trips(entry.getValue())))
                .filter(car -> car.trips() > 0)
                .sorted(Comparator.comparingLong(CarEarnings::earnedMinor).reversed())
                .toList();

        return new EarningsHistory(currency, monthly, byCar,
                earned(byMonth.getOrDefault(current, List.of())),
                earned(byMonth.getOrDefault(current.minusMonths(1), List.of())));
    }

    private static long earned(List<HostEarning> earnings) {
        return earnings.stream().mapToLong(HostEarning::remainingNetMinor).sum();
    }

    private static long trips(List<HostEarning> earnings) {
        return earnings.stream().filter(earning -> earning.remainingNetMinor() > 0).count();
    }

    /** The car's name on its latest trip. */
    private static String carName(List<HostEarning> earnings) {
        return earnings.stream()
                .filter(earning -> Objects.nonNull(earning.getCarName()))
                .max(Comparator.comparing(HostEarning::getTripStart))
                .map(HostEarning::getCarName)
                .orElse(null);
    }
}
