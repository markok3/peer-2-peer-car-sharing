package com.carsharing.messaging.domain.model;

import com.carsharing.messaging.domain.enums.NoticeKind;
import com.carsharing.shared.domain.Guard;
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
     * @param detail the decline reason ({@code DATES_TAKEN} or {@code DECLINED_BY_HOST}) or the cancelling party
     *               ({@code RENTER} or {@code HOST}); {@code null} for the other kinds
     */
    public static SystemNotice about(NoticeKind kind, String renter, String host, TripReference trip, String detail) {
        String car = Objects.isNull(trip.carName()) ? "car" : trip.carName();
        String dates = datesOf(trip);
        return switch (kind) {
            case BOOKING_REQUESTED -> new SystemNotice(kind,
                    "Your request to book the %s for %s was sent to %s. You can message %s here while you wait."
                            .formatted(car, dates, host, host),
                    "%s wants to book your %s for %s. Answer the request before it expires, and message %s here if you have questions."
                            .formatted(renter, car, dates, renter),
                    "Booking request · %s, %s".formatted(car, dates));
            case BOOKING_CONFIRMED -> new SystemNotice(kind,
                    "Your trip with the %s on %s is confirmed. You can message %s here about anything: pick-up, keys or questions about the car."
                            .formatted(car, dates, host),
                    "%s booked your %s for %s. Say hi and share the pick-up details here."
                            .formatted(renter, car, dates),
                    "Trip confirmed · %s, %s".formatted(car, dates));
            case BOOKING_DECLINED -> "DATES_TAKEN".equals(detail)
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
        };
    }

    private static String datesOf(TripReference trip) {
        if (Objects.isNull(trip.startDate()) || Objects.isNull(trip.endDate())) {
            return "your dates";
        }
        return "%s – %s".formatted(DAY.format(LocalDate.parse(trip.startDate())),
                DAY.format(LocalDate.parse(trip.endDate())));
    }

    private static String shorten(String text) {
        return text.length() <= MAX_TEXT ? text : text.substring(0, MAX_TEXT - 1) + "…";
    }
}
