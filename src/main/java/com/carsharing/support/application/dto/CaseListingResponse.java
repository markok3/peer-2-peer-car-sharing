package com.carsharing.support.application.dto;

import java.util.UUID;

/** The car a case is about, as it was named when the case was opened (support v6). */
public record CaseListingResponse(UUID listingId, String carName) {
}
