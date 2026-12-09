package com.carsharing.payments.api.controller;

import com.carsharing.payments.application.dto.DisputeMileageRequest;
import com.carsharing.payments.application.dto.MileageChargeResponse;
import com.carsharing.payments.application.dto.PayMileageRequest;
import com.carsharing.payments.application.service.IMileageChargeService;
import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.shared.security.CurrentAccount;
import com.carsharing.shared.security.enums.AccountKind;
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
import org.springframework.web.bind.annotation.RestController;

/**
 * Charges for a trip's extra kilometres (extra mileage v1): the trip's renter and host see them; the renter pays,
 * confirms and disputes (RENTER only in SecurityConfig for the {@code /me} paths). The amount always comes from the
 * trip.
 */
@RestController
@RequiredArgsConstructor
public class MileageChargeController {

    private final IMileageChargeService mileageCharges;

    /** The caller's charges, newest first: what a renter owes, or what a host's trips were charged. */
    @GetMapping("/api/v1/payments/mileage-charges")
    public List<MileageChargeResponse> mine(@CurrentAccount AuthenticatedUser user) {
        return user.kind() == AccountKind.HOST ? mileageCharges.listHosted(user.id())
                : mileageCharges.listOwed(user.id());
    }

    /** 204 when the trip has no charge for extra kilometres. */
    @GetMapping("/api/v1/payments/mileage-charges/{bookingId}")
    public ResponseEntity<MileageChargeResponse> ofTrip(@CurrentAccount UUID me, @PathVariable UUID bookingId) {
        return mileageCharges.forTrip(me, bookingId).map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    /** Pays with a saved card. May hold a client secret for 3-D Secure: never cached. */
    @PostMapping("/api/v1/payments/me/mileage-charges/{bookingId}/payment")
    public ResponseEntity<MileageChargeResponse> pay(@CurrentAccount UUID me, @PathVariable UUID bookingId,
                                                     @Valid @RequestBody PayMileageRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(mileageCharges.pay(me, bookingId, request));
    }

    /** After 3-D Secure: the backend reads the payment from the provider. */
    @PostMapping("/api/v1/payments/me/mileage-charges/{bookingId}/confirmation")
    public ResponseEntity<MileageChargeResponse> confirm(@CurrentAccount UUID me, @PathVariable UUID bookingId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(mileageCharges.confirm(me, bookingId));
    }

    @PostMapping("/api/v1/payments/me/mileage-charges/{bookingId}/dispute")
    public MileageChargeResponse dispute(@CurrentAccount UUID me, @PathVariable UUID bookingId,
                                         @Valid @RequestBody DisputeMileageRequest request) {
        return mileageCharges.dispute(me, bookingId, request);
    }
}
