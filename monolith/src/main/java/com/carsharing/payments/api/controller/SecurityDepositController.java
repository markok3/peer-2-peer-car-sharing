package com.carsharing.payments.api.controller;

import com.carsharing.payments.application.dto.HoldDepositRequest;
import com.carsharing.payments.application.dto.SecurityDepositResponse;
import com.carsharing.payments.application.service.ISecurityDepositService;
import com.carsharing.shared.security.CurrentAccount;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

/**
 * A trip's security deposit (security deposit v1): its renter and host see it; the renter places, renews and confirms
 * the hold (RENTER only in SecurityConfig for the {@code /me} paths). The amount always comes from the booking.
 */
@RestController
@RequiredArgsConstructor
public class SecurityDepositController {

    private final ISecurityDepositService depositService;

    /** 204 when the trip has no deposit. */
    @GetMapping("/api/v1/payments/trip-deposits/{bookingId}")
    public ResponseEntity<SecurityDepositResponse> get(@CurrentAccount UUID me, @PathVariable UUID bookingId) {
        return depositService.get(me, bookingId).map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    /** Holds (or renews) the deposit on a saved card. May hold a client secret for 3-D Secure: never cached. */
    @PostMapping("/api/v1/payments/me/trip-deposits/{bookingId}/hold")
    public ResponseEntity<SecurityDepositResponse> hold(@CurrentAccount UUID me, @PathVariable UUID bookingId,
                                                        @Valid @RequestBody(required = false) HoldDepositRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(depositService.hold(me, bookingId, request));
    }

    /** After 3-D Secure: the backend reads the hold from the provider. */
    @PostMapping("/api/v1/payments/me/trip-deposits/{bookingId}/confirmation")
    public ResponseEntity<SecurityDepositResponse> confirm(@CurrentAccount UUID me, @PathVariable UUID bookingId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(depositService.confirm(me, bookingId));
    }
}
