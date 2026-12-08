package com.carsharing.booking.api.controller;

import com.carsharing.booking.application.dto.StaffBookingResponse;
import com.carsharing.booking.application.dto.StaffBookingSearchResponse;
import com.carsharing.booking.application.dto.SupportCancelBookingRequest;
import com.carsharing.booking.application.service.IBookingStaffService;
import com.carsharing.booking.domain.enums.BookingStatus;
import com.carsharing.shared.security.CurrentAccount;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Back office for bookings (support v6). Staff tokens only; every call is in the staff audit log. */
@RestController
@RequestMapping("/api/v1/admin/bookings")
@RequiredArgsConstructor
public class BookingAdminController {

    private final IBookingStaffService bookingStaffService;

    @GetMapping
    public StaffBookingSearchResponse search(@RequestParam(required = false) UUID bookingId,
                                             @RequestParam(required = false) UUID renterId,
                                             @RequestParam(required = false) UUID hostId,
                                             @RequestParam(required = false) UUID listingId,
                                             @RequestParam(required = false) BookingStatus status,
                                             @RequestParam(defaultValue = "0") int page,
                                             @RequestParam(defaultValue = "20") int size) {
        return bookingStaffService.search(bookingId, renterId, hostId, listingId, status, page, size);
    }

    @GetMapping("/{bookingId}")
    public StaffBookingResponse get(@PathVariable UUID bookingId) {
        return bookingStaffService.get(bookingId);
    }

    @PostMapping("/{bookingId}/cancellation")
    public StaffBookingResponse cancel(@PathVariable UUID bookingId, @CurrentAccount UUID staff,
                                       @Valid @RequestBody SupportCancelBookingRequest request) {
        return bookingStaffService.cancel(bookingId, staff, request);
    }
}
