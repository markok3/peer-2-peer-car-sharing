package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.Money;
import java.util.Objects;
import java.util.UUID;

/**
 * Value object (not persisted): the renter's payment hold for a booking, as Payments reported it. The rules about
 * whether a booking may be placed with it are here, so they stay in Booking's domain.
 *
 * @param authorized      Payments says a new booking may be placed with it now (authorized, recent, chargeable)
 * @param linkedBookingId the booking already placed with this hold, or {@code null}
 * @param deliveryAirport the airport the hold was quoted for (delivery v1), or {@code null}
 * @param deliveryLatitude the address point the hold was quoted for, or {@code null}
 */
public record PaymentHold(UUID id, RenterId renterId, ListingId listingId, DateRange period, Money amount,
                          boolean authorized, UUID linkedBookingId, String deliveryAirport, Double deliveryLatitude,
                          Double deliveryLongitude) {

    public PaymentHold {
        Guard.notNull(id, "paymentAuthorizationId");
        Guard.notNull(renterId, "renterId");
        Guard.notNull(listingId, "listingId");
        Guard.notNull(period, "period");
        Guard.notNull(amount, "amount");
    }

    /**
     * Throws unless a booking of this renter, car and dates at this price may be placed with the hold: it is the
     * renter's own, authorized, for exactly this car, these dates and this delivery place, covers the price (with the
     * delivery fee), and no other booking used it.
     */
    void ensureGuarantees(BookingId bookingId, RenterId renter, ListingId listing, DateRange trip, Money price,
                          Delivery delivery) {
        if (!renterId.equals(renter)) {
            throw new BusinessRuleViolationException("This payment is not yours");
        }
        if (!authorized) {
            throw new BusinessRuleViolationException("This payment can't be used any more. Please pay again.");
        }
        if (Objects.nonNull(linkedBookingId) && !linkedBookingId.equals(bookingId.value())) {
            throw new BusinessRuleViolationException("This payment was already used for another booking");
        }
        if (!listingId.equals(listing) || !period.equals(trip)) {
            throw new BusinessRuleViolationException("This payment is for another car or other dates. Start again.");
        }
        boolean sameDelivery = Objects.isNull(delivery)
                ? Objects.isNull(deliveryAirport) && Objects.isNull(deliveryLatitude)
                : delivery.isAt(deliveryAirport, deliveryLatitude, deliveryLongitude);
        if (!sameDelivery) {
            throw new BusinessRuleViolationException("This payment is for another delivery place. Start again.");
        }
        if (!amount.currency().equals(price.currency()) || amount.amount().compareTo(price.amount()) < 0) {
            throw new BusinessRuleViolationException("The price changed. Please check the new price and pay again.");
        }
    }
}
