package com.carsharing.balances.api.controller;

import com.carsharing.balances.application.dto.HostEarningResponse;
import com.carsharing.balances.application.dto.StaffHostMoneyResponse;
import com.carsharing.balances.application.service.IStaffBalanceService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Hosts' money for staff (STAFF, SecurityConfig's {@code /api/v1/admin/**}), read-only. Every view is recorded in
 * the staff audit log like every admin request. Never cached.
 */
@RestController
@RequestMapping("/api/v1/admin/balances")
@RequiredArgsConstructor
public class StaffBalanceController {

    private final IStaffBalanceService staffBalances;

    @GetMapping("/hosts/{hostId}")
    public ResponseEntity<StaffHostMoneyResponse> hostMoney(@PathVariable UUID hostId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(staffBalances.hostMoney(hostId));
    }

    @GetMapping("/earnings")
    public ResponseEntity<List<HostEarningResponse>> earningsOfTrip(@RequestParam UUID bookingId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(staffBalances.earningsOfTrip(bookingId));
    }
}
