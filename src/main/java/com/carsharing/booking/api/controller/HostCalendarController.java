package com.carsharing.booking.api.controller;

import com.carsharing.booking.application.dto.BlockDatesRequest;
import com.carsharing.booking.application.dto.CalendarBlockResponse;
import com.carsharing.booking.application.dto.HostCalendarResponse;
import com.carsharing.booking.application.service.IHostCalendarService;
import com.carsharing.shared.security.CurrentAccount;
import jakarta.validation.Valid;
import java.time.LocalDate;
import com.carsharing.booking.application.dto.HostCarResponse;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * A host's calendar of one of their cars (HOST only; the calendar checks it is their car).
 */
@RestController
@RequestMapping("/api/v1/host-calendars")
@RequiredArgsConstructor
public class HostCalendarController {

    private final IHostCalendarService hostCalendarService;

    /** @param to exclusive */
    /** The host's cars, to pick a calendar. */
    @GetMapping
    public List<HostCarResponse> cars(@CurrentAccount UUID actor) {
        return hostCalendarService.carsOf(actor);
    }

    @GetMapping("/{listingId}")
    public HostCalendarResponse calendar(@CurrentAccount UUID actor, @PathVariable UUID listingId,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                                         @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return hostCalendarService.calendarOf(actor, listingId, from, to);
    }

    @PostMapping("/{listingId}/blocks")
    @ResponseStatus(HttpStatus.CREATED)
    public CalendarBlockResponse block(@CurrentAccount UUID actor, @PathVariable UUID listingId,
                                       @Valid @RequestBody BlockDatesRequest request) {
        return hostCalendarService.block(actor, listingId, request);
    }

    /** Unblocks (the block is kept as history). */
    @PostMapping("/{listingId}/blocks/{blockId}/removal")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unblock(@CurrentAccount UUID actor, @PathVariable UUID listingId, @PathVariable UUID blockId) {
        hostCalendarService.unblock(actor, listingId, blockId);
    }
}
