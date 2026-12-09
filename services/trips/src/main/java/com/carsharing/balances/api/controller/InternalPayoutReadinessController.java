package com.carsharing.balances.api.controller;

import com.carsharing.balances.application.dto.PayoutReadinessResponse;
import com.carsharing.balances.application.service.IPayoutAccountService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Hosts' port {@code hosts.PayoutReadiness} over HTTP (migration step 10, D3): the accounts service asks while a host
 * is onboarding whether their payout account is ready. A query answered from Balances' own payout accounts (one hop);
 * a host Balances never heard of is not ready. Only a service token of the {@code services} realm reaches it
 * ({@code /internal/**}, D13); the gateway never routes it.
 */
@RestController
@RequestMapping("/internal/v1/payout-readiness")
@RequiredArgsConstructor
public class InternalPayoutReadinessController {

    private final IPayoutAccountService payoutAccounts;

    @GetMapping("/{hostId}")
    public PayoutReadinessResponse readiness(@PathVariable UUID hostId) {
        return new PayoutReadinessResponse(hostId, payoutAccounts.isReady(hostId));
    }
}
