package com.carsharing.support.api.controller;

import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.shared.security.CurrentAccount;
import com.carsharing.support.application.dto.AssignRequest;
import com.carsharing.support.application.dto.PostMessageRequest;
import com.carsharing.support.application.dto.PriorityRequest;
import com.carsharing.support.application.dto.StaffCaseResponse;
import com.carsharing.support.application.dto.StaffCaseSummaryResponse;
import com.carsharing.support.application.dto.StaffEntryPageResponse;
import com.carsharing.support.application.dto.StaffEntryResponse;
import com.carsharing.support.application.dto.StaffOpenCaseRequest;
import com.carsharing.support.application.dto.StaffReplyRequest;
import com.carsharing.support.application.dto.StatusRequest;
import com.carsharing.support.application.dto.SupportStatsResponse;
import com.carsharing.support.application.enums.CaseQueue;
import com.carsharing.support.application.service.IStaffCaseService;
import com.carsharing.support.domain.enums.RequesterKind;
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

/** HTTP only. The staff console's cases (STAFF only: {@code /api/v1/admin/**} in {@code SecurityConfig}). */
@RestController
@RequestMapping("/api/v1/admin/support")
@RequiredArgsConstructor
public class StaffCaseController {

    private final IStaffCaseService staffCaseService;

    /**
     * A queue; or every case about a car or a trip ({@code listingId}, {@code bookingId}, support v6), or the case
     * following a damage claim ({@code claimId}, claims v2); or every case of one requester ({@code requesterKind}
     * and {@code requesterId}).
     */
    @GetMapping("/cases")
    public List<StaffCaseSummaryResponse> queue(@CurrentAccount AuthenticatedUser agent,
                                                @RequestParam(defaultValue = "OPEN") CaseQueue queue,
                                                @RequestParam(required = false) RequesterKind requesterKind,
                                                @RequestParam(required = false) UUID requesterId,
                                                @RequestParam(required = false) UUID listingId,
                                                @RequestParam(required = false) UUID bookingId,
                                                @RequestParam(required = false) UUID claimId) {
        return staffCaseService.queue(agent, queue, requesterKind, requesterId, listingId, bookingId, claimId);
    }

    /** Staff open a case on behalf of a renter or host (a phone call, an email). */
    @PostMapping("/cases")
    @ResponseStatus(HttpStatus.CREATED)
    public StaffCaseResponse open(@CurrentAccount AuthenticatedUser agent,
                                  @Valid @RequestBody StaffOpenCaseRequest request) {
        return staffCaseService.open(agent, request);
    }

    @GetMapping("/cases/{caseId}")
    public StaffCaseResponse get(@PathVariable UUID caseId) {
        return staffCaseService.get(caseId);
    }

    /** The whole thread with internal notes, oldest to newest. */
    @GetMapping("/cases/{caseId}/entries")
    public StaffEntryPageResponse entries(@PathVariable UUID caseId, @RequestParam(required = false) Long before,
                                          @RequestParam(required = false) Integer limit) {
        return staffCaseService.entries(caseId, before, limit);
    }

    @PostMapping("/cases/{caseId}/replies")
    @ResponseStatus(HttpStatus.CREATED)
    public StaffEntryResponse reply(@CurrentAccount AuthenticatedUser agent, @PathVariable UUID caseId,
                                    @Valid @RequestBody StaffReplyRequest request) {
        return staffCaseService.reply(agent, caseId, request);
    }

    /** An internal note: never shown to the requester. */
    @PostMapping("/cases/{caseId}/notes")
    @ResponseStatus(HttpStatus.CREATED)
    public StaffEntryResponse note(@CurrentAccount AuthenticatedUser agent, @PathVariable UUID caseId,
                                   @Valid @RequestBody PostMessageRequest request) {
        return staffCaseService.note(agent, caseId, request);
    }

    @PutMapping("/cases/{caseId}/assignee")
    public StaffCaseResponse assign(@PathVariable UUID caseId, @Valid @RequestBody AssignRequest request) {
        return staffCaseService.assign(caseId, request);
    }

    @PutMapping("/cases/{caseId}/priority")
    public StaffCaseResponse reprioritize(@PathVariable UUID caseId, @Valid @RequestBody PriorityRequest request) {
        return staffCaseService.reprioritize(caseId, request);
    }

    @PutMapping("/cases/{caseId}/status")
    public StaffCaseResponse setStatus(@CurrentAccount AuthenticatedUser agent, @PathVariable UUID caseId,
                                       @Valid @RequestBody StatusRequest request) {
        return staffCaseService.setStatus(agent, caseId, request);
    }

    @GetMapping("/stats")
    public SupportStatsResponse stats(@CurrentAccount AuthenticatedUser agent) {
        return staffCaseService.stats(agent);
    }
}
