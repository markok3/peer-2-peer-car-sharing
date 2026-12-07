package com.carsharing.booking.application.service.impl;

import com.carsharing.booking.application.dto.UnavailablePeriodResponse;
import com.carsharing.booking.application.mapper.BookingDtoMapper;
import com.carsharing.booking.application.service.IPublicCalendarService;
import com.carsharing.booking.domain.exception.CarNotBookableException;
import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.booking.domain.repository.CarCalendarRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class PublicCalendarServiceImpl implements IPublicCalendarService {

    /** The car page asks for at most this many days at once. */
    private static final int MAX_DAYS = 400;

    private final CarCalendarRepository calendars;
    private final BookingDtoMapper mapper;

    @Override
    public List<UnavailablePeriodResponse> unavailablePeriods(UUID listingId, LocalDate from, LocalDate to) {
        LocalDate until = to.isAfter(from.plusDays(MAX_DAYS)) ? from.plusDays(MAX_DAYS) : to;
        ListingId id = mapper.toListingId(listingId);
        return calendars.findById(id)
                .map(calendar -> mapper.toUnavailablePeriods(calendar.unavailablePeriods(from, until)))
                .orElseThrow(() -> new CarNotBookableException(id));
    }
}
