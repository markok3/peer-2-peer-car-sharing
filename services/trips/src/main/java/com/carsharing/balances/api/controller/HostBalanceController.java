package com.carsharing.balances.api.controller;

import com.carsharing.balances.application.dto.EarningsHistoryResponse;
import com.carsharing.balances.application.dto.HostBalanceResponse;
import com.carsharing.balances.application.dto.HostEarningResponse;
import com.carsharing.balances.application.dto.PayoutResponse;
import com.carsharing.balances.application.service.IHostBalanceService;
import com.carsharing.balances.application.service.IPayoutService;
import com.carsharing.shared.security.CurrentAccount;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** The logged-in host's money. Hosts only (SecurityConfig); the host is always the caller. Never cached. */
@RestController
@RequestMapping("/api/v1/balances/me")
@RequiredArgsConstructor
public class HostBalanceController {

    private final IHostBalanceService hostBalanceService;
    private final IPayoutService payoutService;

    @GetMapping
    public ResponseEntity<HostBalanceResponse> balance(@CurrentAccount UUID me) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(hostBalanceService.balanceOf(me));
    }

    @GetMapping("/earnings")
    public ResponseEntity<List<HostEarningResponse>> earnings(@CurrentAccount UUID me) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(hostBalanceService.earningsOf(me));
    }

    /** What the host earned month by month and car by car, for the host portal's Dashboard and Performance tabs. */
    @GetMapping("/earnings-history")
    public ResponseEntity<EarningsHistoryResponse> earningsHistory(@CurrentAccount UUID me,
                                                                   @RequestParam(defaultValue = "12") int months) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(hostBalanceService.earningsHistoryOf(me, months));
    }

    /** Earnings sent to the host's payout account, newest first. */
    @GetMapping("/payouts")
    public ResponseEntity<List<PayoutResponse>> payouts(@CurrentAccount UUID me) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(payoutService.mine(me));
    }
}
