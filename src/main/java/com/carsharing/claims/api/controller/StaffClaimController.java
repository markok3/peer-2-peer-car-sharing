package com.carsharing.claims.api.controller;

import com.carsharing.claims.application.dto.ClaimStatsResponse;
import com.carsharing.claims.application.dto.ClaimSummaryResponse;
import com.carsharing.claims.application.dto.ClaimTextRequest;
import com.carsharing.claims.application.dto.DamageClaimResponse;
import com.carsharing.claims.application.dto.DecideClaimRequest;
import com.carsharing.claims.application.service.IStaffClaimService;
import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.shared.security.CurrentAccount;
import jakarta.validation.Valid;
import java.util.List;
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
 * HTTP only. Damage claims for our staff (STAFF, {@code SecurityConfig}); every request is in the staff audit log.
 */
@RestController
@RequestMapping("/api/v1/admin/claims")
@RequiredArgsConstructor
public class StaffClaimController {

    private final IStaffClaimService staffClaimService;

    /**
     * Claims matching every given filter. {@code status}: {@code ALL}, {@code OPEN}, {@code DECIDED} or one status
     * ({@code FILED}, {@code IN_REVIEW}, {@code ACCEPTED}, {@code APPROVED}, {@code PARTLY_APPROVED}, {@code DENIED},
     * {@code WITHDRAWN}).
     */
    @GetMapping
    public List<ClaimSummaryResponse> search(@RequestParam(required = false) String status,
                                             @RequestParam(required = false) UUID listingId,
                                             @RequestParam(required = false) UUID hostId,
                                             @RequestParam(required = false) UUID renterId,
                                             @RequestParam(required = false) UUID bookingId) {
        return staffClaimService.search(status, listingId, hostId, renterId, bookingId);
    }

    @GetMapping("/stats")
    public ClaimStatsResponse stats() {
        return staffClaimService.stats();
    }

    @GetMapping("/{claimId}")
    public DamageClaimResponse get(@PathVariable UUID claimId) {
        return staffClaimService.claim(claimId);
    }

    @PostMapping("/{claimId}/decision")
    public DamageClaimResponse decide(@CurrentAccount AuthenticatedUser staff, @PathVariable UUID claimId,
                                      @Valid @RequestBody DecideClaimRequest request) {
        return staffClaimService.decide(staff, claimId, request);
    }

    /** An internal note, never shown to the host or the renter. */
    @PostMapping("/{claimId}/notes")
    public DamageClaimResponse note(@CurrentAccount AuthenticatedUser staff, @PathVariable UUID claimId,
                                    @Valid @RequestBody ClaimTextRequest request) {
        return staffClaimService.note(staff, claimId, request);
    }
}
