package com.carsharing.balances.api.controller;

import com.carsharing.balances.application.dto.OnboardingSessionResponse;
import com.carsharing.balances.application.dto.PayoutAccountResponse;
import com.carsharing.balances.application.service.IPayoutAccountService;
import com.carsharing.shared.security.CurrentAccount;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Where the logged-in host is paid. Hosts only (SecurityConfig); the host is always the caller. The host's bank and
 * identity details go to the provider's onboarding component, never through this API.
 */
@RestController
@RequestMapping("/api/v1/balances/me/payout-account")
@RequiredArgsConstructor
public class PayoutAccountController {

    private final IPayoutAccountService payoutAccountService;

    @GetMapping
    public ResponseEntity<PayoutAccountResponse> get(@CurrentAccount UUID me) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(payoutAccountService.mine(me));
    }

    /** Opens the account at the provider; again returns the same account. */
    @PutMapping
    public PayoutAccountResponse open(@CurrentAccount UUID me) {
        return payoutAccountService.open(me);
    }

    /** A session for the provider's onboarding component: holds a secret, never cached. */
    @PostMapping("/onboarding-session")
    public ResponseEntity<OnboardingSessionResponse> onboardingSession(@CurrentAccount UUID me) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(payoutAccountService.startOnboarding(me));
    }

    /** Re-reads the account from the provider (after the onboarding component closes). */
    @PostMapping("/refresh")
    public PayoutAccountResponse refresh(@CurrentAccount UUID me) {
        return payoutAccountService.refresh(me);
    }
}
