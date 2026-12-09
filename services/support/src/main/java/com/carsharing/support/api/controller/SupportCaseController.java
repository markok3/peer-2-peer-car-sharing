package com.carsharing.support.api.controller;

import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.shared.security.CurrentAccount;
import com.carsharing.support.application.dto.CaseMessagePageResponse;
import com.carsharing.support.application.dto.CaseMessageResponse;
import com.carsharing.support.application.dto.CaseResponse;
import com.carsharing.support.application.dto.MarkReadRequest;
import com.carsharing.support.application.dto.OpenCaseRequest;
import com.carsharing.support.application.dto.PostMessageRequest;
import com.carsharing.support.application.dto.RateRequest;
import com.carsharing.support.application.dto.UnreadResponse;
import com.carsharing.support.application.service.ISupportCaseService;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP only. A renter's or host's own support cases (RENTER or HOST, {@code SecurityConfig}); the requester is always
 * the caller.
 */
@RestController
@RequestMapping("/api/v1/support")
@RequiredArgsConstructor
public class SupportCaseController {

    private final ISupportCaseService supportCaseService;

    @GetMapping("/cases")
    public List<CaseResponse> mine(@CurrentAccount AuthenticatedUser user) {
        return supportCaseService.mine(user);
    }

    @PostMapping("/cases")
    @ResponseStatus(HttpStatus.CREATED)
    public CaseResponse open(@CurrentAccount AuthenticatedUser user, @Valid @RequestBody OpenCaseRequest request) {
        return supportCaseService.open(user, request);
    }

    @GetMapping("/cases/{caseId}")
    public CaseResponse get(@CurrentAccount AuthenticatedUser user, @PathVariable UUID caseId) {
        return supportCaseService.get(user, caseId);
    }

    @GetMapping("/cases/{caseId}/messages")
    public CaseMessagePageResponse messages(@CurrentAccount AuthenticatedUser user, @PathVariable UUID caseId,
                                            @RequestParam(required = false) Long before,
                                            @RequestParam(required = false) Integer limit) {
        return supportCaseService.messages(user, caseId, before, limit);
    }

    @PostMapping("/cases/{caseId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    public CaseMessageResponse write(@CurrentAccount AuthenticatedUser user, @PathVariable UUID caseId,
                                     @Valid @RequestBody PostMessageRequest request) {
        return supportCaseService.write(user, caseId, request);
    }

    @PutMapping("/cases/{caseId}/read-marker")
    public CaseResponse markRead(@CurrentAccount AuthenticatedUser user, @PathVariable UUID caseId,
                                 @Valid @RequestBody MarkReadRequest request) {
        return supportCaseService.markRead(user, caseId, request);
    }

    /** The requester says the problem is solved. */
    @PostMapping("/cases/{caseId}/resolution")
    public CaseResponse solve(@CurrentAccount AuthenticatedUser user, @PathVariable UUID caseId) {
        return supportCaseService.solve(user, caseId);
    }

    @PutMapping("/cases/{caseId}/satisfaction")
    public CaseResponse rate(@CurrentAccount AuthenticatedUser user, @PathVariable UUID caseId,
                             @Valid @RequestBody RateRequest request) {
        return supportCaseService.rate(user, caseId, request);
    }

    /** How many of the caller's cases have an agent reply they haven't read (for badges). */
    @GetMapping("/unread")
    public UnreadResponse unread(@CurrentAccount AuthenticatedUser user) {
        return supportCaseService.unread(user);
    }
}
