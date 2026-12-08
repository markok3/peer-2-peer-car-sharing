package com.carsharing.payments.api.controller;

import com.carsharing.payments.application.dto.ClaimChargeResponse;
import com.carsharing.payments.application.dto.PayClaimRequest;
import com.carsharing.payments.application.service.IClaimChargeService;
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
 * The logged-in renter pays what they owe for damage claims (claims v2). Renters only (SecurityConfig); the renter is
 * always the caller and the amount always comes from the claim.
 */
@RestController
@RequestMapping("/api/v1/payments/me/claim-charges")
@RequiredArgsConstructor
public class ClaimChargeController {

    private final IClaimChargeService claimChargeService;

    @GetMapping
    public List<ClaimChargeResponse> list(@CurrentAccount UUID me) {
        return claimChargeService.listMine(me);
    }

    @GetMapping("/{claimId}")
    public ClaimChargeResponse get(@CurrentAccount UUID me, @PathVariable UUID claimId) {
        return claimChargeService.mine(me, claimId);
    }

    /** Charges a saved card. May hold a client secret for 3-D Secure: never cached. */
    @PostMapping("/{claimId}/payment")
    public ResponseEntity<ClaimChargeResponse> pay(@CurrentAccount UUID me, @PathVariable UUID claimId,
                                                   @Valid @RequestBody PayClaimRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(claimChargeService.pay(me, claimId, request));
    }

    /** After 3-D Secure: the backend reads the charge from the provider. */
    @PostMapping("/{claimId}/confirmation")
    public ResponseEntity<ClaimChargeResponse> confirm(@CurrentAccount UUID me, @PathVariable UUID claimId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(claimChargeService.confirm(me, claimId));
    }
}
