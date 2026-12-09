package com.carsharing.booking.api.controller;

import com.carsharing.booking.application.dto.CarAvailabilityRequest;
import com.carsharing.booking.application.dto.CarAvailabilityResponse;
import com.carsharing.booking.application.service.ICarCalendarService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Listing's port {@code listing.ListingAvailability} over HTTP (migration step 9, D2): the catalog service's search
 * asks once per search which of its hits are taken on the asked dates. A query, answered from Booking's own car
 * calendars (one hop). A POST only because the list of ids can be long; it changes nothing. Only a service token of
 * the {@code services} realm reaches it ({@code /internal/**}, D13); the gateway never routes it.
 */
@RestController
@RequestMapping("/internal/v1/car-availability")
@RequiredArgsConstructor
public class InternalCarAvailabilityController {

    private final ICarCalendarService carCalendarService;

    @PostMapping
    public CarAvailabilityResponse unavailable(@Valid @RequestBody CarAvailabilityRequest request) {
        return new CarAvailabilityResponse(carCalendarService.unavailableListingIds(request.listingIds(),
                request.startDate(), request.endDate()));
    }
}
