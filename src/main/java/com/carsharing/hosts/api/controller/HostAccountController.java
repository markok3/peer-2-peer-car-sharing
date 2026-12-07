package com.carsharing.hosts.api.controller;

import com.carsharing.hosts.application.dto.AcceptAgreementRequest;
import com.carsharing.hosts.application.dto.ChangePayoutAccountRequest;
import com.carsharing.hosts.application.dto.ChangeProfilePhotoRequest;
import com.carsharing.hosts.application.dto.RequestPhoneCodeRequest;
import com.carsharing.hosts.application.dto.VerifyPhoneNumberRequest;
import com.carsharing.hosts.application.dto.ChangeEmailPreferencesRequest;
import com.carsharing.hosts.application.dto.ChangeSmsPreferencesRequest;
import com.carsharing.hosts.application.dto.ChangeNameRequest;
import com.carsharing.hosts.application.dto.ChangePasswordRequest;
import com.carsharing.hosts.application.dto.ConfirmEmailChangeRequest;
import com.carsharing.hosts.application.dto.RequestEmailChangeRequest;
import com.carsharing.hosts.application.dto.HostAccountResponse;
import com.carsharing.hosts.application.service.IHostAccountService;
import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.shared.security.CurrentAccount;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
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

    @PutMapping("/profile-photo")
    public HostAccountResponse changeProfilePhoto(@CurrentAccount UUID me,
                                                  @Valid @RequestBody ChangeProfilePhotoRequest request) {
        return hostAccountService.changeProfilePhoto(me, request);
    }

    /** Sends a one-time code by SMS to the number (202: the code is on its way). */
    @PostMapping("/phone-verification")
    public ResponseEntity<Void> requestPhoneCode(@CurrentAccount UUID me,
                                                 @Valid @RequestBody RequestPhoneCodeRequest request) {
        hostAccountService.requestPhoneCode(me, request);
        return ResponseEntity.accepted().build();
    }

    /** Keeps the number when the code is right. */
    @PutMapping("/phone-number")
    public HostAccountResponse verifyPhoneNumber(@CurrentAccount UUID me,
                                                 @Valid @RequestBody VerifyPhoneNumberRequest request) {
        return hostAccountService.verifyPhoneNumber(me, request);
    }

    /** Payout placeholder: the account is saved, no payment provider is connected yet. */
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

    /** Which optional emails the host gets (account and security emails are always sent). */
    @PutMapping("/email-preferences")
    public HostAccountResponse changeEmailPreferences(@CurrentAccount UUID me,
                                                @Valid @RequestBody ChangeEmailPreferencesRequest request) {
        return hostAccountService.changeEmailPreferences(me, request);
    }

    /** Which optional text messages the host gets on their verified mobile number (codes are always sent). */
    @PutMapping("/sms-preferences")
    public HostAccountResponse changeSmsPreferences(@CurrentAccount UUID me,
                                                    @Valid @RequestBody ChangeSmsPreferencesRequest request) {
        return hostAccountService.changeSmsPreferences(me, request);
    }

    /** Changes the name of the login and the account. */
    @PutMapping("/name")
    public HostAccountResponse changeName(@CurrentAccount UUID me, @Valid @RequestBody ChangeNameRequest request) {
        return hostAccountService.changeName(me, request);
    }

    /**
     * Asks to change the email (needs the current password): the new address gets a confirmation link, the current
     * one a notice. 422 with {@code fieldErrors.currentPassword} for a wrong password, 429 after too many.
     */
    @PostMapping("/email-change")
    public HostAccountResponse requestEmailChange(@CurrentAccount UUID me,
                                                  @Valid @RequestBody RequestEmailChangeRequest request) {
        return hostAccountService.requestEmailChange(me, request);
    }

    /** Confirms the pending email change with the token from the link. */
    @PostMapping("/email-change/confirmation")
    public HostAccountResponse confirmEmailChange(@CurrentAccount UUID me,
                                                  @Valid @RequestBody ConfirmEmailChangeRequest request) {
        return hostAccountService.confirmEmailChange(me, request);
    }

    @PostMapping("/email-change/cancellation")
    public HostAccountResponse cancelEmailChange(@CurrentAccount UUID me) {
        return hostAccountService.cancelEmailChange(me);
    }

    /** Changes the password (needs the current one) and signs out the other sessions. 204. */
    @PutMapping("/password")
    public ResponseEntity<Void> changePassword(AuthenticatedUser user,
                                               @Valid @RequestBody ChangePasswordRequest request) {
        hostAccountService.changePassword(user, request);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/closure")
    public HostAccountResponse close(@CurrentAccount UUID me) {
        return hostAccountService.closeMine(me);
    }
}
