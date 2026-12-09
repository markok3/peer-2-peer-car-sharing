package com.carsharing.booking.api.controller;

import com.carsharing.booking.application.dto.HostPerformanceResponse;
import com.carsharing.booking.application.service.IHostPerformanceService;
import com.carsharing.shared.security.CurrentAccount;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * The logged-in host's trips, utilization and reliability for the host portal (HOST only, SecurityConfig).
 * The host is always the caller.
 */
@RestController
@RequestMapping("/api/v1/host-performance")
@RequiredArgsConstructor
public class HostPerformanceController {

    private final IHostPerformanceService hostPerformanceService;

    /** @param months 1 to 24 calendar months, the current one included */
    @GetMapping
    public HostPerformanceResponse performance(@CurrentAccount UUID host,
                                               @RequestParam(defaultValue = "12") int months) {
        return hostPerformanceService.performanceOf(host, months);
    }
}
