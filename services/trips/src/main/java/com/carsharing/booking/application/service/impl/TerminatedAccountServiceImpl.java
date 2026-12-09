package com.carsharing.booking.application.service.impl;

import com.carsharing.booking.application.service.ITerminatedAccountService;
import com.carsharing.booking.domain.enums.BookingStatus;
import com.carsharing.booking.domain.model.Booking;
import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.RenterId;
import com.carsharing.booking.domain.repository.BookingRepository;
import java.time.Instant;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class TerminatedAccountServiceImpl implements ITerminatedAccountService {

    /** What can still be stopped: a trip under way goes on, and our team looks after it. */
    private static final Set<BookingStatus> OPEN = EnumSet.of(BookingStatus.REQUESTED, BookingStatus.CONFIRMED);

    private final BookingRepository bookings;

    @Override
    @Transactional(readOnly = true)
    public List<BookingId> openBookingsOfRenter(RenterId renterId) {
        return bookings.findByRenterIdAndStatusIn(renterId, OPEN).stream().map(Booking::getId).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingId> openBookingsOfHost(HostId hostId) {
        return bookings.findByHostIdAndStatusIn(hostId, OPEN).stream().map(Booking::getId).toList();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void endBecauseAccountTerminated(BookingId id, UUID staffId, Instant now) {
        bookings.findById(id).ifPresent(booking -> {
            booking.endBecauseAccountTerminated(staffId, now);
            bookings.save(booking);
        });
    }
}
