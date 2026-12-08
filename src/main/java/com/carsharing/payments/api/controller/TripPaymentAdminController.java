package com.carsharing.payments.api.controller;

import com.carsharing.payments.application.dto.GoodwillRefundRequest;
import com.carsharing.payments.application.dto.StaffTripPaymentResponse;
import com.carsharing.payments.application.service.ITripPaymentStaffService;
import com.carsharing.shared.security.CurrentAccount;
import com.carsharing.shared.security.CurrentUser;
import com.carsharing.shared.security.StaffRoles;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Back office for trip payments (support v6). Staff tokens only; every call is in the staff audit log. */
@RestController
@RequestMapping("/api/v1/admin/trip-payments")
@RequiredArgsConstructor
public class TripPaymentAdminController {

    private final ITripPaymentStaffService tripPaymentStaffService;

    @GetMapping
    public List<StaffTripPaymentResponse> ofBooking(@RequestParam UUID bookingId) {
        return tripPaymentStaffService.paymentsOfBooking(bookingId);
    }

    @PostMapping("/{tripPaymentId}/goodwill-refunds")
    public StaffTripPaymentResponse refundGoodwill(@PathVariable UUID tripPaymentId, @CurrentAccount UUID staff,
                                                   @Valid @RequestBody GoodwillRefundRequest request) {
        return tripPaymentStaffService.refundGoodwill(tripPaymentId, staff, CurrentUser.hasRole(StaffRoles.SUPERVISOR),
                request);
    }
}
