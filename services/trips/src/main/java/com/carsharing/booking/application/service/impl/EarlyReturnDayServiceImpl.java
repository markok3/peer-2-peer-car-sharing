package com.carsharing.booking.application.service.impl;

import com.carsharing.booking.application.service.IEarlyReturnDayService;
import com.carsharing.booking.domain.enums.BookingStatus;
import com.carsharing.booking.domain.enums.EarlyReturnStatus;
import com.carsharing.booking.domain.model.Booking;
import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.repository.BookingRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class EarlyReturnDayServiceImpl implements IEarlyReturnDayService {

    private final BookingRepository bookings;

    @Override
    @Transactional(readOnly = true)
    public List<BookingId> passedDays(LocalDate today) {
        return bookings.findByStatusAndEarlyReturn_StatusInAndEarlyReturn_ReturnDateBefore(BookingStatus.IN_PROGRESS,
                        List.of(EarlyReturnStatus.REQUESTED, EarlyReturnStatus.ACCEPTED), today).stream()
                .map(Booking::getId)
                .toList();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void dayPassed(BookingId id, LocalDate today, Instant now) {
        bookings.findById(id).ifPresent(booking -> {
            booking.earlyReturnDayPassed(today, now);
            bookings.save(booking);
        });
    }
}
