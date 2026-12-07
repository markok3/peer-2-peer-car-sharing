package com.carsharing.booking.application.service.impl;

import com.carsharing.booking.application.service.ITripReminderService;
import com.carsharing.booking.domain.enums.BookingStatus;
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
public class TripReminderServiceImpl implements ITripReminderService {

    private final BookingRepository bookings;

    @Override
    @Transactional(readOnly = true)
    public List<BookingId> pickUpsDue(LocalDate today) {
        return bookings.findByStatusAndPeriodStartDateAndPickUpRemindedAtIsNull(BookingStatus.CONFIRMED,
                        today.plusDays(1)).stream()
                .map(Booking::getId)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<BookingId> returnsDue(LocalDate today) {
        return bookings.findByStatusAndPeriodEndDateAndReturnRemindedAtIsNull(BookingStatus.IN_PROGRESS,
                        today.plusDays(1)).stream()
                .map(Booking::getId)
                .toList();
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void remindOfPickUp(BookingId id, LocalDate today, Instant now) {
        bookings.findById(id).ifPresent(booking -> {
            booking.remindOfPickUp(today, now);
            bookings.save(booking);
        });
    }

    @Override
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void remindOfReturn(BookingId id, LocalDate today, Instant now) {
        bookings.findById(id).ifPresent(booking -> {
            booking.remindOfReturn(today, now);
            bookings.save(booking);
        });
    }
}
