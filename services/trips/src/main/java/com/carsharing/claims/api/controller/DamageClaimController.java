package com.carsharing.claims.api.controller;

import com.carsharing.claims.application.dto.AnswerClaimRequest;
import com.carsharing.claims.application.dto.ClaimSummaryResponse;
import com.carsharing.claims.application.dto.ClaimTextRequest;
import com.carsharing.claims.application.dto.DamageClaimResponse;
import com.carsharing.claims.application.dto.FileClaimRequest;
import com.carsharing.claims.application.dto.FilingOptionsResponse;
import com.carsharing.claims.application.service.IDamageClaimService;
import com.carsharing.shared.security.AuthenticatedUser;
import com.carsharing.shared.security.CurrentAccount;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP only. Damage claims for the trip's host and renter. Which kind of account may call what is in
 * {@code SecurityConfig}; {@code DamageClaim} decides whether the caller takes part in the trip.
 */
@RestController
@RequestMapping("/api/v1/claims")
@RequiredArgsConstructor
public class DamageClaimController {

    private final IDamageClaimService claimService;

    /** Whether the host can file a claim about the trip now, and the damage its inspections found (HOST). */
    @GetMapping("/filing")
    public FilingOptionsResponse filingOptions(@CurrentAccount UUID host, @RequestParam UUID bookingId) {
        return claimService.filingOptions(host, bookingId);
    }

    /** The host files a claim (HOST). */
    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public DamageClaimResponse file(@CurrentAccount UUID host, @Valid @RequestBody FileClaimRequest request) {
        return claimService.file(host, request);
    }

    /** The host's claims, newest first; one car's with {@code listingId} (HOST). */
    @GetMapping("/mine")
    public List<ClaimSummaryResponse> mine(@CurrentAccount UUID host,
                                           @RequestParam(required = false) UUID listingId) {
        return claimService.filedBy(host, listingId);
    }

    /** Claims about the renter's trips (RENTER). */
    @GetMapping("/about-me")
    public List<ClaimSummaryResponse> aboutMe(@CurrentAccount UUID renter) {
        return claimService.about(renter);
    }

    /** The trip's claim, if any (a list of at most one). */
    @GetMapping
    public List<ClaimSummaryResponse> forTrip(@CurrentAccount AuthenticatedUser user, @RequestParam UUID bookingId) {
        return claimService.forTrip(user, bookingId);
    }

    @GetMapping("/{claimId}")
    public DamageClaimResponse get(@CurrentAccount AuthenticatedUser user, @PathVariable UUID claimId) {
        return claimService.claim(user, claimId);
    }

    /** The renter accepts or disputes the claim (RENTER). */
    @PostMapping("/{claimId}/answer")
    public DamageClaimResponse answer(@CurrentAccount UUID renter, @PathVariable UUID claimId,
                                      @Valid @RequestBody AnswerClaimRequest request) {
        return claimService.answer(renter, claimId, request);
    }

    @PostMapping("/{claimId}/comments")
    public DamageClaimResponse comment(@CurrentAccount AuthenticatedUser user, @PathVariable UUID claimId,
                                       @Valid @RequestBody ClaimTextRequest request) {
        return claimService.comment(user, claimId, request);
    }

    /** The host takes the claim back (HOST). */
    @PostMapping("/{claimId}/withdrawal")
    public DamageClaimResponse withdraw(@CurrentAccount UUID host, @PathVariable UUID claimId) {
        return claimService.withdraw(host, claimId);
    }
}
