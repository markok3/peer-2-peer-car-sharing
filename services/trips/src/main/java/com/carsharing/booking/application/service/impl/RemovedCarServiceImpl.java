package com.carsharing.booking.application.service.impl;

import com.carsharing.booking.application.dto.TripUnderWayResponse;
import com.carsharing.booking.application.service.IRemovedCarService;
import com.carsharing.booking.domain.enums.BookingStatus;
import com.carsharing.booking.domain.model.Booking;
import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.booking.domain.repository.BookingRepository;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class RemovedCarServiceImpl implements IRemovedCarService {

    private final BookingRepository bookings;

    @Override
    @Transactional(readOnly = true)
    public TripUnderWayResponse tripUnderWay(UUID listingId) {
        return new TripUnderWayResponse(listingId,
                bookings.existsByListingIdAndStatus(new ListingId(listingId), BookingStatus.IN_PROGRESS));
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingId> upcomingTripsOf(ListingId listingId) {
        return bookings.findByListingIdAndStatus(listingId, BookingStatus.CONFIRMED).stream()
                .map(Booking::getId)
                .toList();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void cancelBecauseCarDelisted(BookingId id, Instant now) {
        bookings.findById(id).ifPresent(booking -> {
            booking.cancelBecauseCarDelisted(now);
            bookings.save(booking);
        });
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void cancelBecauseCarRemoved(BookingId id, UUID staffId, Instant now) {
        bookings.findById(id).ifPresent(booking -> {
            booking.cancelBecauseCarRemoved(staffId, now);
            bookings.save(booking);
        });
    }
}
