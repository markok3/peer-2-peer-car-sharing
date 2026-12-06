package com.carsharing.accounts.api.controller;

import com.carsharing.accounts.application.dto.RegisterAccountRequest;
import com.carsharing.accounts.application.dto.RenameAccountRequest;
import com.carsharing.accounts.application.dto.RenterAccountResponse;
import com.carsharing.accounts.application.dto.SubmitDriverLicenseRequest;
import com.carsharing.accounts.application.service.IRenterAccountService;
import com.carsharing.shared.api.ApiHeaders;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP only. The acting account is passed in the {@code X-Account-Id} header until authentication is added.
 */
@RestController
@RequestMapping("/api/v1/renters")
@RequiredArgsConstructor
public class RenterAccountController {

    private final IRenterAccountService renterAccountService;

    @PostMapping
    public ResponseEntity<RenterAccountResponse> register(@Valid @RequestBody RegisterAccountRequest request) {
        RenterAccountResponse renter = renterAccountService.register(request);
        return ResponseEntity.created(URI.create("/api/v1/renters/" + renter.id())).body(renter);
    }

    @GetMapping("/{renterId}")
    public RenterAccountResponse get(@PathVariable UUID renterId) {
        return renterAccountService.getRenter(renterId);
    }

    @PutMapping("/{renterId}/name")
    public RenterAccountResponse rename(@RequestHeader(ApiHeaders.ACCOUNT_ID) UUID actor, @PathVariable UUID renterId,
                                       @Valid @RequestBody RenameAccountRequest request) {
        return renterAccountService.rename(actor, renterId, request);
    }

    @PutMapping("/{renterId}/driver-license")
    public RenterAccountResponse submitDriverLicense(@RequestHeader(ApiHeaders.ACCOUNT_ID) UUID actor,
                                                     @PathVariable UUID renterId,
                                                     @Valid @RequestBody SubmitDriverLicenseRequest request) {
        return renterAccountService.submitDriverLicense(actor, renterId, request);
    }

    @PostMapping("/{renterId}/driver-license/verification")
    public RenterAccountResponse verifyDriverLicense(@PathVariable UUID renterId) {
        return renterAccountService.verifyDriverLicense(renterId);
    }

    @PostMapping("/{renterId}/deactivation")
    public RenterAccountResponse deactivate(@RequestHeader(ApiHeaders.ACCOUNT_ID) UUID actor,
                                            @PathVariable UUID renterId) {
        return renterAccountService.deactivate(actor, renterId);
    }
}
