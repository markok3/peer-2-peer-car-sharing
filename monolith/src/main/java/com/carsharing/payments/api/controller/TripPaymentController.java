package com.carsharing.payments.api.controller;

import com.carsharing.payments.application.dto.CancellationRefundResponse;
import com.carsharing.payments.application.dto.TripAuthorizationRequest;
import com.carsharing.payments.application.dto.TripAuthorizationResponse;
import com.carsharing.payments.application.dto.TripPaymentResponse;
import com.carsharing.payments.application.service.ITripPaymentService;
import com.carsharing.shared.security.CurrentAccount;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The logged-in renter pays for trips. Renters only (SecurityConfig); the renter is always the caller and the amount
 * always comes from Booking, so neither is ever read from the request.
 */
@RestController
@RequestMapping("/api/v1/payments/me")
@RequiredArgsConstructor
public class TripPaymentController {

    private final ITripPaymentService tripPaymentService;

    /** Holds the trip's price on a saved card. May hold a client secret for 3-D Secure: never cached. */
    @PostMapping("/trip-authorizations")
    public ResponseEntity<TripAuthorizationResponse> authorize(@CurrentAccount UUID me,
                                                               @Valid @RequestBody TripAuthorizationRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(tripPaymentService.authorize(me, request));
    }

    /** After 3-D Secure: the backend reads the hold from the provider. */
    @PostMapping("/trip-authorizations/{authorizationId}/confirmation")
    public ResponseEntity<TripAuthorizationResponse> confirm(@CurrentAccount UUID me,
                                                             @PathVariable UUID authorizationId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(tripPaymentService.confirm(me, authorizationId));
    }

    /** What the renter would get back if they cancelled this booking now. */
    @GetMapping("/bookings/{bookingId}/cancellation-refund")
    public CancellationRefundResponse cancellationRefund(@CurrentAccount UUID me, @PathVariable UUID bookingId) {
        return tripPaymentService.cancellationRefund(me, bookingId);
    }

    @GetMapping("/trip-payments")
    public List<TripPaymentResponse> list(@CurrentAccount UUID me) {
        return tripPaymentService.listMine(me);
    }
}
