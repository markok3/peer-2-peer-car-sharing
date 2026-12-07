package com.carsharing.booking.application.service.impl;

import com.carsharing.booking.application.config.BookingProperties;
import com.carsharing.booking.application.dto.HostPerformanceResponse;
import com.carsharing.booking.application.mapper.HostPerformanceDtoMapper;
import com.carsharing.booking.application.service.IHostPerformanceService;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.HostTrackRecord;
import com.carsharing.booking.domain.repository.BookingRepository;
import com.carsharing.booking.domain.repository.CarCalendarRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Thin: loads the host's bookings and car calendars (the same repositories as every use case), lets
 * {@link HostTrackRecord} count, maps the result. The host is always the caller.
 */
@Service
@RequiredArgsConstructor
public class HostPerformanceServiceImpl implements IHostPerformanceService {

    private final BookingRepository bookings;
    private final CarCalendarRepository calendars;
    private final HostPerformanceDtoMapper mapper;
    private final BookingProperties properties;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public HostPerformanceResponse performanceOf(UUID host, int months) {
        HostId hostId = new HostId(host);
        LocalDate today = LocalDate.now(clock.withZone(properties.zone()));
        return mapper.toResponse(HostTrackRecord.of(bookings.findByHostId(hostId), calendars.findByHostId(hostId),
                months, today, properties.zone()));
    }
}
