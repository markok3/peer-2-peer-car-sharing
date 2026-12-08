package com.carsharing.booking.domain.model;

import com.carsharing.booking.domain.enums.EarlyReturnStatus;
import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.Money;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;

/**
 * Value object: the renter's latest request to bring the car back before the booked return day, and the host's
 * answer. Each change returns a new value; {@link Booking} decides which changes are allowed. Earlier requests of the
 * same trip live on in the booking's change history.
 * <p>
 * Stored in the {@code early_return_*} columns of {@code booking.bookings}; all of them {@code null} when the renter
 * never asked.
 *
 * @param returnDate       the day the renter wants to return the car (the agreed day once accepted)
 * @param bookedReturnDate the return day the renter booked, which the request would replace
 * @param renterMessage    the renter's note to the host; may be {@code null}
 * @param hostMessage      the host's note when answering; may be {@code null}
 * @param refundAmount     accepted requests (and what became of them): what the host chose to give back for the unused
 *                         days (0 for nothing), paid only once the car is back ({@code RETURNED}); {@code null}
 *                         otherwise
 */
@Embeddable
public record EarlyReturn(
        @Column(name = "early_return_date") LocalDate returnDate,
        @Column(name = "early_return_booked_end_date") LocalDate bookedReturnDate,
        @Enumerated(EnumType.STRING) @Column(name = "early_return_status") EarlyReturnStatus status,
        @Column(name = "early_return_requested_at") Instant requestedAt,
        @Column(name = "early_return_renter_message") String renterMessage,
        @Column(name = "early_return_answered_at") Instant answeredAt,
        @Column(name = "early_return_host_message") String hostMessage,
        @Column(name = "early_return_refund_amount") BigDecimal refundAmount,
        @Column(name = "early_return_refund_currency") String refundCurrency
) {

    public static final int MAX_MESSAGE = 500;

    public EarlyReturn {
        Guard.notNull(returnDate, "returnDate");
        Guard.notNull(bookedReturnDate, "bookedReturnDate");
        Guard.notNull(status, "status");
        Guard.notNull(requestedAt, "requestedAt");
        Guard.isTrue(returnDate.isBefore(bookedReturnDate), "The early return day must be before the booked return day");
        renterMessage = note(renterMessage);
        hostMessage = note(hostMessage);
    }

    /** A new, open request. */
    static EarlyReturn requested(LocalDate returnDate, LocalDate bookedReturnDate, String message, Instant now) {
        return new EarlyReturn(returnDate, bookedReturnDate, EarlyReturnStatus.REQUESTED, now, message, null, null,
                null, null);
    }

    public boolean isOpen() {
        return status == EarlyReturnStatus.REQUESTED;
    }

    public boolean isAccepted() {
        return status == EarlyReturnStatus.ACCEPTED;
    }

    /**
     * Charged days the renter will not use: the full days after the new return day, up to the booked return day. The
     * return day itself always counts as used, also when the car comes back the same day it is asked.
     */
    public long unusedDays() {
        return Math.max(0, bookedReturnDate.toEpochDay() - returnDate.toEpochDay() - 1);
    }

    /**
     * The trip's new end once the car came back on {@link #returnDate()}: that day, but never before the day after the
     * pick-up day, because a trip keeps at least its first day (a same-day return, a development setting, keeps it).
     */
    public LocalDate endOfTripStartedOn(LocalDate pickUpDay) {
        LocalDate firstPossibleEnd = pickUpDay.plusDays(1);
        return returnDate.isBefore(firstPossibleEnd) ? firstPossibleEnd : returnDate;
    }

    /** What the host gave back; {@code null} unless accepted. */
    public Money refund() {
        return Objects.isNull(refundAmount) ? null : Money.of(refundAmount, refundCurrency);
    }

    EarlyReturn accepted(Money refund, String message, Instant now) {
        Guard.notNull(refund, "refund");
        return new EarlyReturn(returnDate, bookedReturnDate, EarlyReturnStatus.ACCEPTED, requestedAt, renterMessage,
                Guard.notNull(now, "now"), message, refund.amount(), refund.currency());
    }

    /** The trip ended on the agreed day: the refund is due. */
    EarlyReturn returned() {
        return withStatus(EarlyReturnStatus.RETURNED);
    }

    /** The agreed day passed with the trip still under way: nothing is refunded. */
    EarlyReturn missed() {
        return withStatus(EarlyReturnStatus.MISSED);
    }

    private EarlyReturn withStatus(EarlyReturnStatus next) {
        return new EarlyReturn(returnDate, bookedReturnDate, next, requestedAt, renterMessage, answeredAt, hostMessage,
                refundAmount, refundCurrency);
    }

    EarlyReturn declined(String message, Instant now) {
        return closed(EarlyReturnStatus.DECLINED, message, now);
    }

    EarlyReturn withdrawn(Instant now) {
        return closed(EarlyReturnStatus.WITHDRAWN, null, now);
    }

    EarlyReturn lapsed(Instant now) {
        return closed(EarlyReturnStatus.LAPSED, null, now);
    }

    private EarlyReturn closed(EarlyReturnStatus closedAs, String message, Instant now) {
        return new EarlyReturn(returnDate, bookedReturnDate, closedAs, requestedAt, renterMessage,
                Guard.notNull(now, "now"), message, null, null);
    }

    private static String note(String text) {
        if (Objects.isNull(text) || text.isBlank()) {
            return null;
        }
        String stripped = text.strip();
        Guard.isTrue(stripped.length() <= MAX_MESSAGE, "Keep the message under %d characters".formatted(MAX_MESSAGE));
        return stripped;
    }
}
