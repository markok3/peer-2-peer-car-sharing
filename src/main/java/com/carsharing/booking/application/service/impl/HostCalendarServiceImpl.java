package com.carsharing.booking.application.service.impl;

import com.carsharing.booking.application.config.BookingProperties;
import com.carsharing.booking.application.dto.BlockDatesRequest;
import com.carsharing.booking.application.dto.CalendarBlockResponse;
import com.carsharing.booking.application.dto.HostCalendarResponse;
import com.carsharing.booking.application.mapper.BookingDtoMapper;
import com.carsharing.booking.application.service.IHostCalendarService;
import com.carsharing.booking.domain.enums.BookingStatus;
import com.carsharing.booking.domain.exception.CarNotBookableException;
import com.carsharing.booking.domain.model.BlockId;
import com.carsharing.booking.domain.model.Booking;
import com.carsharing.booking.domain.model.CalendarBlock;
import com.carsharing.booking.domain.model.CarCalendar;
import com.carsharing.booking.domain.model.ListingId;
import com.carsharing.booking.domain.repository.BookingRepository;
import com.carsharing.booking.domain.repository.CarCalendarRepository;
import com.carsharing.shared.domain.DateRange;
import java.time.Clock;
import java.time.LocalDate;
import com.carsharing.booking.application.dto.HostCarResponse;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
@RequiredArgsConstructor
public class HostCalendarServiceImpl implements IHostCalendarService {

    /** Trips that hold the car's days. */
    private static final Set<BookingStatus> TRIPS = EnumSet.of(BookingStatus.CONFIRMED,
            BookingStatus.IN_PROGRESS, BookingStatus.COMPLETED);

    private final CarCalendarRepository calendars;
    private final BookingRepository bookings;
    private final BookingDtoMapper mapper;
    private final Clock clock;
    private final BookingProperties properties;

    @Override
    @Transactional(readOnly = true)
    public List<HostCarResponse> carsOf(UUID actor) {
        return calendars.findByHostId(mapper.toHostId(actor)).stream()
                .sorted(Comparator.comparing((CarCalendar calendar) -> !calendar.isBookable())
                        .thenComparing(calendar -> String.valueOf(calendar.getCarSummary() == null
                                ? null : calendar.getCarSummary().carName())))
                .map(mapper::toHostCar)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public HostCalendarResponse calendarOf(UUID actor, UUID listingId, LocalDate from, LocalDate to) {
        CarCalendar calendar = loadOwn(actor, listingId);
        DateRange window = DateRange.of(from, to);
        List<Booking> inWindow = bookings.findByListingId(calendar.getListingId()).stream()
                .filter(booking -> booking.getPeriod().overlaps(window))
                .toList();
        List<Booking> requests = inWindow.stream().filter(Booking::isRequest).toList();
        return mapper.toHostCalendar(calendar,
                inWindow.stream().filter(booking -> TRIPS.contains(booking.getStatus()))
                        .map(mapper::toResponse).toList(),
                requests.stream().map(request -> mapper.toResponse(request,
                        requests.stream().anyMatch(request::overlaps))).toList(),
                mapper.toBlockResponses(calendar.activeBlocks(window)));
    }

    @Override
    public CalendarBlockResponse block(UUID actor, UUID listingId, BlockDatesRequest request) {
        CarCalendar calendar = loadOwn(actor, listingId);
        BlockId blockId = BlockId.newId();
        DateRange period = DateRange.of(request.startDate(), request.endDate());
        calendar.block(blockId, period, request.note(), LocalDate.now(clock.withZone(properties.zone())));
        CarCalendar saved = calendars.save(calendar);
        CalendarBlock block = saved.activeBlocks(period).stream()
                .filter(candidate -> candidate.getId().equals(blockId))
                .findFirst()
                .orElseThrow();
        return mapper.toBlockResponse(block);
    }

    @Override
    public void unblock(UUID actor, UUID listingId, UUID blockId) {
        CarCalendar calendar = loadOwn(actor, listingId);
        calendar.unblock(new BlockId(blockId));
        calendars.save(calendar);
    }

    private CarCalendar loadOwn(UUID actor, UUID listingId) {
        ListingId id = mapper.toListingId(listingId);
        CarCalendar calendar = calendars.findById(id).orElseThrow(() -> new CarNotBookableException(id));
        calendar.ensureHostedBy(mapper.toHostId(actor));
        return calendar;
    }
}
