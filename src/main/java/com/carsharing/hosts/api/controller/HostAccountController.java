package com.carsharing.hosts.api.controller;

import com.carsharing.hosts.application.dto.AcceptAgreementRequest;
import com.carsharing.hosts.application.dto.ChangePayoutAccountRequest;
import com.carsharing.hosts.application.dto.HostAccountResponse;
import com.carsharing.hosts.application.service.IHostAccountService;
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
 * The logged-in host's own account and contractor onboarding. HTTP only. Spring Security lets only tokens of the
 * realm {@code hosts} (role {@code HOST}) in; the account is always the caller's.
 */
@RestController
@RequestMapping("/api/v1/hosts/me")
@RequiredArgsConstructor
public class HostAccountController {

    private final IHostAccountService hostAccountService;

    /** Called by the frontend after every login. Opens the account (onboarding) the first time. */
    @PutMapping
    public HostAccountResponse linkLogin(AuthenticatedUser user) {
        return hostAccountService.linkLogin(user);
    }

    @GetMapping
    public HostAccountResponse get(@CurrentAccount UUID me) {
        return hostAccountService.getMine(me);
    }

    @PutMapping("/payout-account")
    public HostAccountResponse changePayoutAccount(@CurrentAccount UUID me,
                                                   @Valid @RequestBody ChangePayoutAccountRequest request) {
        return hostAccountService.changePayoutAccount(me, request);
    }

    @PostMapping("/agreement-acceptance")
    public HostAccountResponse acceptAgreement(@CurrentAccount UUID me,
                                               @Valid @RequestBody AcceptAgreementRequest request) {
        return hostAccountService.acceptAgreement(me, request);
    }

    @PostMapping("/activation")
    public HostAccountResponse activate(@CurrentAccount UUID me) {
        return hostAccountService.activate(me);
    }

    @PostMapping("/closure")
    public HostAccountResponse close(@CurrentAccount UUID me) {
        return hostAccountService.closeMine(me);
    }
}
