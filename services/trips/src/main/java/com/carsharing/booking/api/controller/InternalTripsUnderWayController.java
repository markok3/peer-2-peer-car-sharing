package com.carsharing.booking.api.controller;

import com.carsharing.booking.application.dto.TripUnderWayResponse;
import com.carsharing.booking.application.service.IRemovedCarService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Listing's port {@code listing.TripsUnderWay} over HTTP (car removal v1): the catalog service asks before a host
 * delists a car or our team removes it whether a renter has it on a trip right now. A query, answered from Booking's
 * own bookings (one hop). Only a service token of the {@code services} realm reaches it ({@code /internal/**}, D13);
 * the gateway never routes it.
 */
@RestController
@RequestMapping("/internal/v1/trips-under-way")
@RequiredArgsConstructor
public class InternalTripsUnderWayController {

    private final IRemovedCarService removedCarService;

    @GetMapping("/{listingId}")
    public TripUnderWayResponse tripUnderWay(@PathVariable UUID listingId) {
        return removedCarService.tripUnderWay(listingId);
    }
}
