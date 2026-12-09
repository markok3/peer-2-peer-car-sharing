package com.carsharing.booking.api.controller;

import com.carsharing.booking.application.dto.UnavailablePeriodResponse;
import com.carsharing.booking.application.service.IPublicCalendarService;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import com.carsharing.booking.application.dto.DeliveryQuoteResponse;
import com.carsharing.booking.application.dto.DeliveryRequestDto;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.ModelAttribute;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Public: the days a car cannot be picked up, for greying them out on the car page.
 */
@RestController
@RequestMapping("/api/v1/car-calendars")
@RequiredArgsConstructor
public class CarCalendarController {

    private final IPublicCalendarService publicCalendarService;

    /**
     * @param to exclusive; at most about 13 months after {@code from}
     */
    @GetMapping("/{listingId}/unavailable-periods")
    public List<UnavailablePeriodResponse> unavailablePeriods(
            @PathVariable UUID listingId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return publicCalendarService.unavailablePeriods(listingId, from, to);
    }

    /**
     * Delivery v1: whether the host delivers the car to this airport ({@code airport=SKP}) or address point
     * ({@code address}, {@code latitude}, {@code longitude}) for these dates, and the fee.
     */
    @GetMapping("/{listingId}/delivery-quote")
    public DeliveryQuoteResponse deliveryQuote(
            @PathVariable UUID listingId,
            @Valid @ModelAttribute DeliveryRequestDto place,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        return publicCalendarService.deliveryQuote(listingId, place, startDate, endDate);
    }
}
