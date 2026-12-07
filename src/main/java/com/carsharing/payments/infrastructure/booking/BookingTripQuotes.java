package com.carsharing.payments.infrastructure.booking;

import com.carsharing.booking.TripDelivery;
import com.carsharing.booking.TripQuote;
import com.carsharing.payments.domain.model.DeliveryPlace;
import java.util.Objects;
import com.carsharing.booking.TripQuotes;
import com.carsharing.payments.application.port.ITripQuotes;
import com.carsharing.payments.application.port.TripPriceQuote;
import com.carsharing.payments.domain.model.Amount;
import com.carsharing.payments.domain.model.HostId;
import com.carsharing.payments.domain.model.ListingId;
import com.carsharing.payments.domain.model.RenterId;
import com.carsharing.shared.domain.DateRange;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * Anticorruption layer to Booking's open host service {@link TripQuotes}: Booking's decimal {@code Money} becomes
 * Payments' {@link Amount} in minor units, exactly (more decimals than the currency has is an error, never rounded).
 */
@Component
@RequiredArgsConstructor
public class BookingTripQuotes implements ITripQuotes {

    private final TripQuotes tripQuotes;

    @Override
    public Optional<TripPriceQuote> quote(RenterId renterId, ListingId listingId, DateRange period,
                                          DeliveryPlace delivery) {
        TripDelivery place = Objects.isNull(delivery) ? null : new TripDelivery(delivery.airportCode(),
                delivery.address(), delivery.latitude(), delivery.longitude());
        return tripQuotes.quote(renterId.value(), listingId.value(), period.startDate(), period.endDate(), place)
                .map(BookingTripQuotes::toQuote);
    }

    private static TripPriceQuote toQuote(TripQuote quote) {
        return new TripPriceQuote(new ListingId(quote.listingId()), new HostId(quote.hostId()),
                new DateRange(quote.startDate(), quote.endDate()),
                Amount.of(quote.totalPrice().amount(), quote.totalPrice().currency()),
                Objects.isNull(quote.deliveryFee()) ? null
                        : Amount.of(quote.deliveryFee().amount(), quote.deliveryFee().currency()),
                quote.bookable(),
                quote.notBookableReason(), quote.carName());
    }
}
