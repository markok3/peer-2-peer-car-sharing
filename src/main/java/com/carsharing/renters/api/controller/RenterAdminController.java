package com.carsharing.renters.api.controller;

import com.carsharing.renters.application.dto.ReinstateAccountRequest;
import com.carsharing.renters.application.dto.RenterAccountResponse;
import com.carsharing.renters.application.dto.RenterSearchResponse;
import com.carsharing.renters.application.dto.RestrictAccountRequest;
import com.carsharing.renters.application.service.IRenterAccountService;
import com.carsharing.renters.domain.enums.RenterStatus;
import com.carsharing.shared.security.CurrentAccount;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Back office for renter accounts. HTTP only. Spring Security lets only staff tokens (role {@code STAFF}) in;
 * termination needs a supervisor. Every call is in the staff audit log.
 */
@RestController
@RequestMapping("/api/v1/admin/renters")
@RequiredArgsConstructor
public class RenterAdminController {

    private final IRenterAccountService renterAccountService;

    @GetMapping
    public RenterSearchResponse search(@RequestParam(required = false) String q,
                                       @RequestParam(required = false) RenterStatus status,
                                       @RequestParam(defaultValue = "0") int page,
                                       @RequestParam(defaultValue = "20") int size) {
        return renterAccountService.search(q, status, page, size);
    }

    @GetMapping("/{renterId}")
    public RenterAccountResponse get(@PathVariable UUID renterId) {
        return renterAccountService.getRenter(renterId);
    }

    @PostMapping("/{renterId}/suspension")
    public RenterAccountResponse suspend(@PathVariable UUID renterId, @CurrentAccount UUID staff,
                                         @Valid @RequestBody RestrictAccountRequest request) {
        return renterAccountService.suspend(renterId, staff, request);
    }

    @PostMapping("/{renterId}/termination")
    public RenterAccountResponse terminate(@PathVariable UUID renterId, @CurrentAccount UUID staff,
                                           @Valid @RequestBody RestrictAccountRequest request) {
        return renterAccountService.terminate(renterId, staff, request);
    }

    @PostMapping("/{renterId}/reinstatement")
    public RenterAccountResponse reinstate(@PathVariable UUID renterId, @CurrentAccount UUID staff,
                                           @Valid @RequestBody ReinstateAccountRequest request) {
        return renterAccountService.reinstate(renterId, staff, request);
    }
}
