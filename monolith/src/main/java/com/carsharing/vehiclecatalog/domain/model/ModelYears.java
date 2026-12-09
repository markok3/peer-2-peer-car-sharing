package com.carsharing.vehiclecatalog.domain.model;

import com.carsharing.shared.domain.Guard;
import java.time.Year;
import java.util.stream.IntStream;

/**
 * The model years the catalog offers: from {@value #MAX_AGE_YEARS} years ago up to next year's models.
 */
public record ModelYears(int from, int to) {

    public static final int MAX_AGE_YEARS = 20;

    public ModelYears {
        Guard.isTrue(from <= to, "from must not be after to");
    }

    public static ModelYears offeredIn(Year currentYear) {
        return new ModelYears(currentYear.getValue() - MAX_AGE_YEARS, currentYear.getValue() + 1);
    }

    public boolean contains(int year) {
        return year >= from && year <= to;
    }

    public void ensureContains(int year) {
        Guard.isTrue(contains(year), "model year must be between %d and %d".formatted(from, to));
    }

    /** Newest first. */
    public int[] newestFirst() {
        return IntStream.rangeClosed(from, to).map(year -> to - (year - from)).toArray();
    }
}
