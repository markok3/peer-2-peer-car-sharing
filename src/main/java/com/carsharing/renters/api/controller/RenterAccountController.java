package com.carsharing.renters.api.controller;

import com.carsharing.renters.application.dto.ChangeEmailPreferencesRequest;
import com.carsharing.renters.application.dto.RenterAccountResponse;
import com.carsharing.renters.application.dto.LicenseCheckStartResponse;
import com.carsharing.renters.application.dto.StartLicenseCheckRequest;
import com.carsharing.renters.application.service.ILicenseCheckService;
import com.carsharing.renters.application.service.IRenterAccountService;
import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.shared.security.CurrentAccount;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * The logged-in renter's own account. HTTP only. Spring Security lets only tokens of the realm {@code renters}
 * (role {@code RENTER}) in; the account is always the caller's, so there are no account ids in the paths.
 */
@RestController
@RequestMapping("/api/v1/renters/me")
@RequiredArgsConstructor
public class RenterAccountController {

    private final IRenterAccountService renterAccountService;
    private final ILicenseCheckService licenseCheckService;

    /** Called by the frontend after every login. Opens the account the first time. */
    @PutMapping
    public RenterAccountResponse linkLogin(AuthenticatedUser user) {
        return renterAccountService.linkLogin(user);
    }

    @GetMapping
    public RenterAccountResponse get(@CurrentAccount UUID me) {
        return renterAccountService.getMine(me);
    }

    /**
     * Starts the automatic driver's license check: returns the ID verification provider's page to send the renter
     * to. Renters never type their license.
     */
    @PostMapping("/license-checks")
    public LicenseCheckStartResponse startLicenseCheck(@CurrentAccount UUID me,
                                                       @Valid @RequestBody StartLicenseCheckRequest request) {
        return licenseCheckService.start(me, request);
    }

    /** Which optional emails the renter gets (account and security emails are always sent). */
    @PutMapping("/email-preferences")
    public RenterAccountResponse changeEmailPreferences(@CurrentAccount UUID me,
                                                @Valid @RequestBody ChangeEmailPreferencesRequest request) {
        return renterAccountService.changeEmailPreferences(me, request);
    }

    @PostMapping("/closure")
    public RenterAccountResponse close(@CurrentAccount UUID me) {
        return renterAccountService.closeMine(me);
    }
}
