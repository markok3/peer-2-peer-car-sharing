package com.carsharing.booking.application.service;

import com.carsharing.booking.application.dto.UnavailablePeriodResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * What anyone may see of a car's calendar: the days it cannot be picked up, without who holds them.
 */
public interface IPublicCalendarService {

    List<UnavailablePeriodResponse> unavailablePeriods(UUID listingId, LocalDate from, LocalDate to);
}
