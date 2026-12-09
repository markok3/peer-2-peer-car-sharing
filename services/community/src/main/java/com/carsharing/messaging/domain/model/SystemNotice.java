package com.carsharing.messaging.domain.model;

import com.carsharing.messaging.domain.enums.NoticeKind;
import com.carsharing.shared.domain.Guard;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.Objects;

/**
 * What the platform tells both sides of a conversation about one of their bookings. Each side reads its own
 * wording ({@code forRenter}, {@code forHost}); {@code summary} is the neutral line the inbox shows.
 */
public record SystemNotice(NoticeKind kind, String forRenter, String forHost, String summary) {

    public static final int MAX_TEXT = 500;
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);

    public SystemNotice {
        Guard.notNull(kind, "kind");
        forRenter = shorten(Guard.notBlank(forRenter, "forRenter"));
        forHost = shorten(Guard.notBlank(forHost, "forHost"));
        summary = Guard.notBlank(summary, "summary");
    }

    /**
     * The notice of a booking event.
     *
     * @param renter the renter's name as the host sees it
     * @param host   the host's name as the renter sees it
     * @param detail the decline reason ({@code DATES_TAKEN}, {@code DECLINED_BY_HOST} or {@code ACCOUNT_RESTRICTED}), the cancelling party
     *               ({@code RENTER} or {@code HOST}), the asked early return day ({@code yyyy-MM-dd}, early return
     *               requested, accepted, declined, withdrawn or missed), or the refund of a trip ended early
     *               ({@code "45.00 EUR"}, {@code null} for none); {@code null} for the other kinds
     */
    public static SystemNotice about(NoticeKind kind, String renter, String host, TripReference trip, String detail) {
        String car = Objects.isNull(trip.carName()) ? "car" : trip.carName();
        String dates = datesOf(trip);
        return switch (kind) {
            case BOOKING_REQUESTED -> new SystemNotice(kind,
                    "%s has your request to book the %s for %s. You can message them here while you wait."
                            .formatted(host, car, dates),
                    "%s wants to book your %s for %s. Answer the request before it expires, and message %s here if you have questions."
                            .formatted(renter, car, dates, renter),
                    "Booking request · %s, %s".formatted(car, dates));
            case BOOKING_CONFIRMED -> new SystemNotice(kind,
                    "Your trip with the %s on %s is confirmed. You can message %s here about anything: pick-up, keys or questions about the car."
                            .formatted(car, dates, host),
                    "%s booked your %s for %s. Say hi and share the pick-up details here."
                            .formatted(renter, car, dates),
                    "Trip confirmed · %s, %s".formatted(car, dates));
            case BOOKING_DECLINED -> "ACCOUNT_RESTRICTED".equals(detail)
                    ? new SystemNotice(kind,
                    "Our support team ended your request for %s. Your card won't be charged.".formatted(dates),
                    "Our support team ended %s's request for %s.".formatted(renter, dates),
                    "Request ended by support · %s".formatted(dates))
                    : "DATES_TAKEN".equals(detail)
                    ? new SystemNotice(kind,
                    "The %s is no longer free on %s, so your request was declined.".formatted(car, dates),
                    "%s's request for %s was declined because those days are taken.".formatted(renter, dates),
                    "Request declined · %s".formatted(dates))
                    : new SystemNotice(kind,
                    "%s couldn't accept your request for %s.".formatted(host, dates),
                    "You declined %s's request for %s.".formatted(renter, dates),
                    "Request declined · %s".formatted(dates));
            case BOOKING_REQUEST_EXPIRED -> new SystemNotice(kind,
                    "Your request for %s expired because %s didn't answer in time.".formatted(dates, host),
                    "%s's request for %s expired without an answer.".formatted(renter, dates),
                    "Request expired · %s".formatted(dates));
            case BOOKING_CANCELLED -> "HOST".equals(detail)
                    ? new SystemNotice(kind,
                    "%s cancelled your trip on %s.".formatted(host, dates),
                    "You cancelled %s's trip on %s.".formatted(renter, dates),
                    "Trip cancelled · %s".formatted(dates))
                    : "SUPPORT".equals(detail)
                    ? new SystemNotice(kind,
                    "Our support team cancelled your trip on %s. You get everything you paid back.".formatted(dates),
                    "Our support team cancelled %s's trip on %s.".formatted(renter, dates),
                    "Trip cancelled by support · %s".formatted(dates))
                    : new SystemNotice(kind,
                    "You cancelled your trip on %s.".formatted(dates),
                    "%s cancelled the trip on %s.".formatted(renter, dates),
                    "Trip cancelled · %s".formatted(dates));
            case TRIP_STARTED -> new SystemNotice(kind,
                    "Your trip has started. Have a good drive, and message %s here if anything comes up.".formatted(host),
                    "%s picked up the %s. The trip has started.".formatted(renter, car),
                    "Trip started · %s".formatted(car));
            case TRIP_COMPLETED -> new SystemNotice(kind,
                    "Your trip is over. Thanks for driving with %s!".formatted(host),
                    "%s returned the %s. The trip is complete.".formatted(renter, car),
                    "Trip completed · %s".formatted(car));
            case EARLY_RETURN_REQUESTED -> new SystemNotice(kind,
                    "You asked %s to return the %s on %s. You'll hear back here.".formatted(host, car, day(detail)),
                    "%s asks to return the %s early, on %s. Accept or decline it on the trip page."
                            .formatted(renter, car, day(detail)),
                    "Early return asked · %s".formatted(day(detail)));
            case EARLY_RETURN_ACCEPTED -> new SystemNotice(kind,
                    "%s agreed that you return the car on %s. Do the return inspection and end the trip that day; any refund goes out then."
                            .formatted(host, day(detail)),
                    "You agreed that %s returns the %s on %s. The days are freed and any refund is sent once the trip ends that day."
                            .formatted(renter, car, day(detail)),
                    "Early return agreed · %s".formatted(day(detail)));
            case EARLY_RETURN_COMPLETED -> new SystemNotice(kind,
                    Objects.isNull(detail) ? "You returned the %s early, on %s.".formatted(car, day(trip.endDate()))
                            : "You returned the %s early, on %s. %s is on its way back to your card."
                            .formatted(car, day(trip.endDate()), money(detail)),
                    Objects.isNull(detail) ? "%s returned the %s early, on %s.".formatted(renter, car,
                            day(trip.endDate()))
                            : "%s returned the %s early, on %s. %s went back to their card."
                            .formatted(renter, car, day(trip.endDate()), money(detail)),
                    "Returned early · %s".formatted(day(trip.endDate())));
            case EARLY_RETURN_MISSED -> new SystemNotice(kind,
                    "The trip wasn't ended on %s, so the early return lapsed. The trip ends on the booked day, without a refund."
                            .formatted(day(detail)),
                    "%s didn't end the trip on %s, so the early return lapsed. The trip ends on the booked day."
                            .formatted(renter, day(detail)),
                    "Early return lapsed · %s".formatted(day(detail)));
            case EARLY_RETURN_DECLINED -> new SystemNotice(kind,
                    "%s can't take the car back on %s. Your trip still ends on %s."
                            .formatted(host, day(detail), day(trip.endDate())),
                    "You declined %s's early return. The trip still ends on %s.".formatted(renter, day(trip.endDate())),
                    "Early return declined · %s".formatted(day(detail)));
            case EARLY_RETURN_WITHDRAWN -> new SystemNotice(kind,
                    "You withdrew your request to return on %s.".formatted(day(detail)),
                    "%s withdrew their request to return on %s.".formatted(renter, day(detail)),
                    "Early return withdrawn · %s".formatted(day(detail)));
        };
    }

    private static String datesOf(TripReference trip) {
        if (Objects.isNull(trip.startDate()) || Objects.isNull(trip.endDate())) {
            return "your dates";
        }
        return "%s – %s".formatted(DAY.format(LocalDate.parse(trip.startDate())),
                DAY.format(LocalDate.parse(trip.endDate())));
    }

    /** "€45" or "€45.50" from "45.00 EUR"; other currencies as "45.00 USD". */
    private static String money(String amountAndCurrency) {
        String[] parts = amountAndCurrency.split(" ");
        if (parts.length != 2 || !"EUR".equals(parts[1])) {
            return amountAndCurrency;
        }
        BigDecimal amount = new BigDecimal(parts[0]);
        return "€" + (amount.stripTrailingZeros().scale() <= 0 ? amount.toBigInteger().toString()
                : amount.setScale(2, RoundingMode.HALF_UP).toPlainString());
    }

    /** "12 Dec" from an ISO day, or "the booked day" when it is not known. */
    private static String day(String isoDay) {
        return Objects.isNull(isoDay) ? "the booked day" : DAY.format(LocalDate.parse(isoDay));
    }

    private static String shorten(String text) {
        return text.length() <= MAX_TEXT ? text : text.substring(0, MAX_TEXT - 1) + "…";
    }
}
