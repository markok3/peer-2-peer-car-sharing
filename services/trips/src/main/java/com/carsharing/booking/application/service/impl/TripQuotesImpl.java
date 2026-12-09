package com.carsharing.booking.application.service.impl;

import com.carsharing.booking.TripQuote;
import com.carsharing.booking.TripDelivery;
import com.carsharing.booking.TripQuotes;
import com.carsharing.booking.domain.model.DeliveryPoint;
import com.carsharing.shared.domain.Money;
import com.carsharing.booking.application.config.BookingProperties;
import com.carsharing.booking.domain.model.CarCalendar;
import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.booking.domain.model.RenterId;
import com.carsharing.booking.domain.repository.CarCalendarRepository;
import com.carsharing.booking.domain.repository.RenterRepository;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.DateRange;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Answers {@link TripQuotes} from the car's calendar and the local renter copy, with the same rules a booking is
 * placed with ({@code Renter.ensureCanRent}, {@code CarCalendar.ensureBookable}). Read-only: nothing is reserved.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class TripQuotesImpl implements TripQuotes {

    private final CarCalendarRepository calendars;
    private final RenterRepository renters;
    private final BookingProperties properties;
    private final Clock clock;

    @Override
    public Optional<TripQuote> quote(UUID renterId, UUID listingId, LocalDate startDate, LocalDate endDate,
                                     TripDelivery delivery) {
        Optional<CarCalendar> found = calendars.findById(new ListingId(listingId));
        if (found.isEmpty()) {
            return Optional.empty();
        }
        CarCalendar calendar = found.get();
        DateRange period;
        try {
            period = new DateRange(startDate, endDate);
        } catch (BusinessRuleViolationException invalid) {
            return Optional.of(notBookable(calendar, startDate, endDate, 0, invalid.getMessage()));
        }
        try {
            renters.findById(new RenterId(renterId))
                    .orElseThrow(() -> new BusinessRuleViolationException("Verify your driver's license first"))
                    .ensureCanRent(period);
            calendar.ensureBookable(period, clock.instant(), properties.zone(), properties.sameDayBooking());
            Money tripPrice = calendar.priceOf(period);
            Money fee = Objects.isNull(delivery) ? null : calendar.quoteDelivery(new DeliveryPoint(
                    delivery.airportCode(), delivery.address(), delivery.latitude(), delivery.longitude()), period).fee();
            return Optional.of(new TripQuote(listingId, calendar.getHostId().value(), startDate, endDate,
                    (int) period.days(), tripPrice, fee, Objects.isNull(fee) ? tripPrice : tripPrice.plus(fee), true,
                    null, carName(calendar)));
        } catch (BusinessRuleViolationException refused) {
            return Optional.of(notBookable(calendar, startDate, endDate, (int) period.days(), refused.getMessage()));
        }
    }

    private static TripQuote notBookable(CarCalendar calendar, LocalDate startDate, LocalDate endDate, int days,
                                         String reason) {
        Money tripPrice = calendar.getDailyPrice().times(Math.max(days, 0));
        return new TripQuote(calendar.getListingId().value(), calendar.getHostId().value(), startDate, endDate, days,
                tripPrice, null, tripPrice, false, reason, carName(calendar));
    }

    private static String carName(CarCalendar calendar) {
        return Objects.isNull(calendar.getCarSummary()) ? null : calendar.getCarSummary().carName();
    }
}
