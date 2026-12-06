package com.carsharing.renters.api.controller;

import com.carsharing.renters.application.dto.RenterAccountResponse;
import com.carsharing.renters.application.service.IRenterAccountService;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Back office for renter accounts. HTTP only. Spring Security lets only staff tokens (role {@code ADMIN}) in.
 */
@RestController
@RequestMapping("/api/v1/admin/renters")
@RequiredArgsConstructor
public class RenterAdminController {

    private final IRenterAccountService renterAccountService;

    @GetMapping("/{renterId}")
    public RenterAccountResponse get(@PathVariable UUID renterId) {
        return renterAccountService.getRenter(renterId);
    }

    @PostMapping("/{renterId}/driver-license/verification")
    public RenterAccountResponse verifyDriverLicense(@PathVariable UUID renterId) {
        return renterAccountService.verifyDriverLicense(renterId);
    }

    @PostMapping("/{renterId}/suspension")
    public RenterAccountResponse suspend(@PathVariable UUID renterId) {
        return renterAccountService.suspend(renterId);
    }
}
