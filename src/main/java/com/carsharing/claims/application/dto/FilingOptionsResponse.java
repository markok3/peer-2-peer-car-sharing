package com.carsharing.claims.application.dto;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Whether the host can file a claim about a trip now, until when, and the damage reported in its inspections to point
 * at.
 *
 * @param canFile   a claim can be filed now
 * @param whyNot    why not, in words, when {@code canFile} is false
 * @param claimId   the trip's claim, when one was filed already
 * @param fileBefore the end of the filing window
 */
public record FilingOptionsResponse(UUID bookingId, UUID listingId, String carName, LocalDate tripEndDate,
                                    Instant fileBefore, boolean canFile, String whyNot, UUID claimId,
                                    String currency, List<ReportedDamageResponse> damages) {
}
