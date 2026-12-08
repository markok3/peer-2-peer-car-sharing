package com.carsharing.booking.application.service.impl;

import com.carsharing.booking.TripSnapshot;
import com.carsharing.booking.Trips;
import com.carsharing.booking.application.config.BookingProperties;
import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.repository.BookingRepository;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Answers {@link Trips} from the bookings. Read-only.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class TripsImpl implements Trips {

    private final BookingRepository bookings;
    private final BookingProperties properties;

    @Override
    public Optional<TripSnapshot> tripOf(UUID bookingId) {
        return bookings.findById(new BookingId(bookingId))
                .map(booking -> new TripSnapshot(booking.getId().value(), booking.getListingId().value(),
                        booking.getRenterId().value(),
                        booking.getHostId().value(), booking.getPeriod().startDate(),
                        booking.returnDay(), booking.getStatus().name(), booking.carName(),
                        !booking.isDelivered() ? null : booking.getDelivery().isAirport() ? "AIRPORT" : "ADDRESS",
                        booking.endableFrom(properties.sameDayReturn())));
    }
}
