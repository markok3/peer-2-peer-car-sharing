package com.carsharing.booking.application.service;

import com.carsharing.booking.application.dto.DeliveryQuoteResponse;
import com.carsharing.booking.application.dto.DeliveryRequestDto;
import com.carsharing.booking.application.dto.UnavailablePeriodResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * What anyone may see of a car's calendar: the days it cannot be picked up, without who holds them.
 */
public interface IPublicCalendarService {

    List<UnavailablePeriodResponse> unavailablePeriods(UUID listingId, LocalDate from, LocalDate to);

    /**
     * Delivery v1: whether and for how much the host delivers the car to an airport or an address for these dates.
     * Answers in whole kilometres only, so the car's spot can't be worked out.
     */
    DeliveryQuoteResponse deliveryQuote(UUID listingId, DeliveryRequestDto place, LocalDate startDate,
                                        LocalDate endDate);
}
