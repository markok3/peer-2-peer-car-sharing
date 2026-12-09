package com.carsharing.booking.application.service.impl;

import com.carsharing.booking.application.service.IBookingRequestService;
import com.carsharing.booking.domain.enums.BookingStatus;
import com.carsharing.booking.domain.model.Booking;
import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.booking.domain.repository.BookingRepository;
import com.carsharing.shared.domain.DateRange;
import java.time.Instant;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BookingRequestServiceImpl implements IBookingRequestService {

    private final BookingRepository bookings;

    @Override
    @Transactional(readOnly = true)
    public List<BookingId> overdueRequests(Instant now) {
        return bookings.findByStatusAndResponseDeadlineLessThanEqual(BookingStatus.REQUESTED, now).stream()
                .map(Booking::getId)
                .toList();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void expire(BookingId id, Instant now) {
        bookings.findById(id).ifPresent(booking -> {
            booking.expire(now);
            bookings.save(booking);
        });
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingId> requestsOverlapping(ListingId listingId, DateRange period) {
        return bookings.findByListingIdAndStatus(listingId, BookingStatus.REQUESTED).stream()
                .filter(booking -> booking.getPeriod().overlaps(period))
                .map(Booking::getId)
                .toList();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void declineBecauseDatesTaken(BookingId id) {
        bookings.findById(id).ifPresent(booking -> {
            booking.declineBecauseDatesTaken();
            bookings.save(booking);
        });
    }
}
