package com.carsharing.claims.application.service;

import com.carsharing.claims.application.dto.ClaimStatsResponse;
import com.carsharing.claims.application.dto.ClaimSummaryResponse;
import com.carsharing.claims.application.dto.ClaimTextRequest;
import com.carsharing.claims.application.dto.DamageClaimResponse;
import com.carsharing.claims.application.dto.DecideClaimRequest;
import com.carsharing.shared.security.AuthenticatedUser;
import java.util.List;
import java.util.UUID;

/** Damage claims for our staff: search, read, decide and note. */
public interface IStaffClaimService {

    /** Up to 100 claims matching every given filter; claims under review oldest first, the rest newest first. */
    List<ClaimSummaryResponse> search(String status, UUID listingId, UUID hostId, UUID renterId, UUID bookingId);

    DamageClaimResponse claim(UUID claimId);

    DamageClaimResponse decide(AuthenticatedUser staff, UUID claimId, DecideClaimRequest request);

    DamageClaimResponse note(AuthenticatedUser staff, UUID claimId, ClaimTextRequest request);

    ClaimStatsResponse stats();
}
