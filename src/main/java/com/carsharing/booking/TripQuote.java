package com.carsharing.booking;

import com.carsharing.shared.domain.Money;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Published language of {@link TripQuotes}: plain values only.
 *
 * @param tripPrice         daily price × days, in the listing's currency
 * @param deliveryFee       the delivery fee (delivery v1); {@code null} without delivery
 * @param totalPrice        trip price plus the delivery fee: what is paid
 * @param bookable          whether this renter may book these dates of this car right now
 * @param notBookableReason why not, in words for the renter; {@code null} when bookable
 * @param carName           the car's name; {@code null} for cars listed before booking plan v5
 */
public record TripQuote(UUID listingId, UUID hostId, LocalDate startDate, LocalDate endDate, int days,
                        Money tripPrice, Money deliveryFee, Money totalPrice, boolean bookable, String notBookableReason, String carName) {
}
