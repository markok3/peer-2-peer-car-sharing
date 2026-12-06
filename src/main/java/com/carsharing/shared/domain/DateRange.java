package com.carsharing.shared.domain;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import org.jmolecules.ddd.types.ValueObject;

/**
 * A period of whole days: {@code startDate} is the pick-up day (inclusive),
 * {@code endDate} is the return day (exclusive), so back-to-back rentals do not overlap.
 */
public record DateRange(LocalDate startDate, LocalDate endDate) implements ValueObject {

    public DateRange {
        Guard.notNull(startDate, "startDate");
        Guard.notNull(endDate, "endDate");
        Guard.isTrue(endDate.isAfter(startDate), "endDate must be after startDate");
    }

    public static DateRange of(LocalDate startDate, LocalDate endDate) {
        return new DateRange(startDate, endDate);
    }

    public boolean overlaps(DateRange other) {
        return startDate.isBefore(other.endDate) && other.startDate.isBefore(endDate);
    }

    public long days() {
        return ChronoUnit.DAYS.between(startDate, endDate);
    }

    public boolean startsAfter(LocalDate date) {
        return startDate.isAfter(date);
    }
}
