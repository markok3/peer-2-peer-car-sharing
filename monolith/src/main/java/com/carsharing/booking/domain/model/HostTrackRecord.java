package com.carsharing.booking.domain.model;

import com.carsharing.booking.domain.enums.BookingStatus;
import com.carsharing.booking.domain.enums.CancellingParty;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.Money;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Stream;

/**
 * Value object: how a host's car sharing went over a window of whole calendar months (host dashboard v1,
 * {@code docs/host-portal/host-dashboard-v1-research-and-plan.md}, section 5). Built from the host's own bookings and
 * car calendars; the definitions of every number (trip, booked and bookable days, utilization, acceptance, response
 * and cancellation rates) live here and nowhere else.
 * <p>
 * The window is the last {@code months} calendar months up to today, the current month to date. Reliability always
 * looks at the last 365 days, like Turo's host metrics.
 *
 * @param from           first day of the window
 * @param to             the day after the last one counted (tomorrow)
 * @param currency       the currency of the amounts (the latest trip's), or {@code null} without trips
 * @param months         one per calendar month, oldest first
 * @param cars           one per car with a calendar, over the whole window, most booked days first
 * @param trips          what became of the bookings whose pick-up day is in the window; trips under way and upcoming
 *                       ones as they are now
 * @param reliability    how the host answered requests and kept bookings, last 365 days
 * @param last30Days     utilization of the host's cars over the last 30 days
 */
public record HostTrackRecord(LocalDate from, LocalDate to, String currency, List<MonthRecord> months,
                              List<CarRecord> cars, TripCounts trips, Reliability reliability, Utilization last30Days) {

    /** How far back reliability looks. */
    public static final int RELIABILITY_DAYS = 365;

    /** Longest window the host can ask for. */
    public static final int MAX_MONTHS = 24;

    /**
     * @param bookedDays   days of trips in the range
     * @param bookableDays days the cars could be booked in the range
     * @param rate         booked ÷ bookable, at most 1; {@code null} when nothing was bookable
     */
    public record Utilization(long bookedDays, long bookableDays, Double rate) {

        static Utilization of(long booked, long bookable) {
            return new Utilization(booked, bookable,
                    bookable == 0 ? null : Math.min(1.0, (double) booked / bookable));
        }
    }

    /**
     * @param tripsStarted trips whose pick-up day is in the month
     * @param bookingValue daily price × trip days in the month (before the platform fee)
     */
    public record MonthRecord(YearMonth month, long tripsStarted, Utilization utilization, BigDecimal bookingValue) {
    }

    /**
     * @param averageDailyRate booking value ÷ booked days; {@code null} without booked days
     */
    public record CarRecord(UUID listingId, String carName, String thumbnailUrl, boolean bookable,
                            long tripsStarted, long tripsCompleted, Utilization utilization, BigDecimal bookingValue,
                            BigDecimal averageDailyRate) {
    }

    public record TripCounts(long completed, long inProgress, long upcoming, long cancelledByHost,
                             long cancelledByRenter, long declined, long expired) {
    }

    /**
     * Requests are bookings placed as requests; those declined because the dates were taken are left out (the
     * platform declined them, not the host). Rates are {@code null} when there is nothing to count.
     *
     * @param medianResponseMinutes median time from a request to the host's answer
     * @param confirmedBookings     bookings placed in the window that were ever confirmed
     */
    public record Reliability(LocalDate since, long requests, long accepted, long declined, long expired,
                              Double acceptanceRate, Double responseRate, Long medianResponseMinutes,
                              long confirmedBookings, long hostCancellations, Double cancellationRate) {
    }

    public HostTrackRecord {
        Guard.notNull(from, "from");
        Guard.notNull(to, "to");
        months = List.copyOf(months);
        cars = List.copyOf(cars);
    }

    /**
     * @param bookings  all the host's bookings
     * @param calendars all the host's car calendars
     * @param months    1 to {@link #MAX_MONTHS} calendar months, the current one included
     * @param today     today in the booking zone
     * @param zone      the booking zone (for old bookings without a placing time)
     */
    public static HostTrackRecord of(List<Booking> bookings, List<CarCalendar> calendars, int months,
                                     LocalDate today, ZoneId zone) {
        Guard.isTrue(months >= 1 && months <= MAX_MONTHS, "months must be between 1 and " + MAX_MONTHS);
        LocalDate tomorrow = today.plusDays(1);
        YearMonth current = YearMonth.from(today);
        YearMonth first = current.minusMonths(months - 1L);
        DateRange window = DateRange.of(first.atDay(1), tomorrow);
        String currency = bookings.stream()
                .filter(Booking::isTrip)
                .max(Comparator.comparing(Booking::getPeriod, Comparator.comparing(DateRange::startDate)))
                .map(booking -> booking.getTotalPrice().currency())
                .orElse(null);

        List<MonthRecord> monthRecords = Stream.iterate(first, month -> !month.isAfter(current),
                        month -> month.plusMonths(1))
                .map(month -> {
                    LocalDate end = month.plusMonths(1).atDay(1);
                    DateRange range = DateRange.of(month.atDay(1), end.isBefore(tomorrow) ? end : tomorrow);
                    return new MonthRecord(month,
                            count(bookings, booking -> booking.isTrip() && startsWithin(booking, range)),
                            utilization(bookings, calendars, range),
                            bookingValue(bookings, range, currency));
                })
                .toList();

        List<CarRecord> carRecords = calendars.stream()
                .map(calendar -> carRecord(calendar, bookings.stream()
                        .filter(booking -> booking.getListingId().equals(calendar.getListingId())).toList(),
                        window, currency))
                .sorted(Comparator.comparingLong((CarRecord car) -> car.utilization().bookedDays()).reversed()
                        .thenComparing(car -> String.valueOf(car.carName())))
                .toList();

        return new HostTrackRecord(window.startDate(), tomorrow, currency, monthRecords, carRecords,
                tripCounts(bookings, window), reliability(bookings, today, zone),
                utilization(bookings, calendars, DateRange.of(today.minusDays(29), tomorrow)));
    }

    private static CarRecord carRecord(CarCalendar calendar, List<Booking> bookings, DateRange window,
                                       String currency) {
        long booked = bookings.stream().mapToLong(booking -> booking.tripDaysWithin(window)).sum();
        BigDecimal value = bookingValue(bookings, window, currency);
        CarSummary summary = calendar.getCarSummary();
        return new CarRecord(calendar.getListingId().value(),
                Objects.isNull(summary) ? null : summary.carName(),
                Objects.isNull(summary) ? null : summary.thumbnailUrl(),
                calendar.isBookable(),
                count(bookings, booking -> booking.isTrip() && startsWithin(booking, window)),
                count(bookings, booking -> booking.getStatus() == BookingStatus.COMPLETED
                        && startsWithin(booking, window)),
                Utilization.of(booked, calendar.bookableDaysWithin(window)),
                value,
                booked == 0 ? null : value.divide(BigDecimal.valueOf(booked), 2, RoundingMode.HALF_UP));
    }

    private static Utilization utilization(List<Booking> bookings, List<CarCalendar> calendars, DateRange range) {
        long booked = bookings.stream().mapToLong(booking -> booking.tripDaysWithin(range)).sum();
        long bookable = calendars.stream().mapToLong(calendar -> calendar.bookableDaysWithin(range)).sum();
        return Utilization.of(booked, bookable);
    }

    /** Daily price × trip days in the range, in {@code currency}; trips priced in another currency are left out. */
    private static BigDecimal bookingValue(List<Booking> bookings, DateRange range, String currency) {
        return bookings.stream()
                .filter(booking -> booking.getTotalPrice().currency().equals(currency))
                .map(booking -> dailyPriceOf(booking).multiply(BigDecimal.valueOf(booking.tripDaysWithin(range))))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    /** The daily price the trip was priced at; for old bookings without it, the total spread over its days. */
    private static BigDecimal dailyPriceOf(Booking booking) {
        Money daily = booking.getDailyPrice();
        return Objects.nonNull(daily) ? daily.amount()
                : booking.getTotalPrice().amount().divide(BigDecimal.valueOf(booking.getPeriod().days()), 2,
                RoundingMode.HALF_UP);
    }

    private static TripCounts tripCounts(List<Booking> bookings, DateRange window) {
        Predicate<Booking> inWindow = booking -> startsWithin(booking, window);
        return new TripCounts(
                count(bookings, inWindow.and(status(BookingStatus.COMPLETED))),
                count(bookings, status(BookingStatus.IN_PROGRESS)),
                count(bookings, status(BookingStatus.CONFIRMED)),
                count(bookings, inWindow.and(cancelledBy(CancellingParty.HOST))),
                count(bookings, inWindow.and(cancelledBy(CancellingParty.RENTER))),
                count(bookings, inWindow.and(Booking::isDeclinedByHost)),
                count(bookings, inWindow.and(status(BookingStatus.EXPIRED))));
    }

    private static Reliability reliability(List<Booking> bookings, LocalDate today, ZoneId zone) {
        LocalDate since = today.minusDays(RELIABILITY_DAYS - 1L);
        Instant start = since.atStartOfDay(zone).toInstant();
        List<Booking> placed = bookings.stream()
                .filter(booking -> !booking.placedAtOr(zone).isBefore(start))
                .toList();
        List<Booking> requests = placed.stream().filter(Booking::wasRequest).toList();
        long accepted = count(requests, Booking::wasConfirmed);
        long declined = count(requests, Booking::isDeclinedByHost);
        long expired = count(requests, status(BookingStatus.EXPIRED));
        long ended = accepted + declined + expired;
        long confirmed = count(placed, Booking::wasConfirmed);
        long hostCancellations = count(placed, cancelledBy(CancellingParty.HOST));
        List<Long> responseMinutes = requests.stream()
                .map(Booking::responseTime)
                .flatMap(Optional::stream)
                .map(Duration::toMinutes)
                .sorted()
                .toList();
        return new Reliability(since, requests.size(), accepted, declined, expired,
                ratio(accepted, ended), ratio(accepted + declined, ended), median(responseMinutes),
                confirmed, hostCancellations, ratio(hostCancellations, confirmed));
    }

    private static boolean startsWithin(Booking booking, DateRange range) {
        LocalDate start = booking.getPeriod().startDate();
        return !start.isBefore(range.startDate()) && start.isBefore(range.endDate());
    }

    private static Predicate<Booking> status(BookingStatus status) {
        return booking -> booking.getStatus() == status;
    }

    private static Predicate<Booking> cancelledBy(CancellingParty party) {
        return booking -> booking.getStatus() == BookingStatus.CANCELLED && booking.getCancelledBy() == party;
    }

    private static long count(List<Booking> bookings, Predicate<Booking> predicate) {
        return bookings.stream().filter(predicate).count();
    }

    private static Double ratio(long part, long whole) {
        return whole == 0 ? null : (double) part / whole;
    }

    private static Long median(List<Long> sorted) {
        if (sorted.isEmpty()) {
            return null;
        }
        int middle = sorted.size() / 2;
        return sorted.size() % 2 == 1 ? sorted.get(middle) : (sorted.get(middle - 1) + sorted.get(middle)) / 2;
    }
}
