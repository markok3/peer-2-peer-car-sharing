package com.carsharing.claims.application.service;

import com.carsharing.claims.application.dto.AnswerClaimRequest;
import com.carsharing.claims.application.dto.ClaimSummaryResponse;
import com.carsharing.claims.application.dto.ClaimTextRequest;
import com.carsharing.claims.application.dto.DamageClaimResponse;
import com.carsharing.claims.application.dto.FileClaimRequest;
import com.carsharing.claims.application.dto.FilingOptionsResponse;
import com.carsharing.shared.security.AuthenticatedUser;
import java.util.List;
import java.util.UUID;

/** Damage claims for the trip's host and renter. */
public interface IDamageClaimService {

    /** Whether the host can file a claim about this trip now, and the damage reported in its inspections. */
    FilingOptionsResponse filingOptions(UUID host, UUID bookingId);

    DamageClaimResponse file(UUID host, FileClaimRequest request);

    /** The host's claims, newest first; only one car's when {@code listingId} is given. */
    List<ClaimSummaryResponse> filedBy(UUID host, UUID listingId);

    /** Claims about the renter's trips, newest first. */
    List<ClaimSummaryResponse> about(UUID renter);

    DamageClaimResponse claim(AuthenticatedUser viewer, UUID claimId);

    /** The trip's claim, if the host filed one (a list of at most one). */
    List<ClaimSummaryResponse> forTrip(AuthenticatedUser viewer, UUID bookingId);

    DamageClaimResponse answer(UUID renter, UUID claimId, AnswerClaimRequest request);

    DamageClaimResponse comment(AuthenticatedUser author, UUID claimId, ClaimTextRequest request);

    DamageClaimResponse withdraw(UUID host, UUID claimId);
}
