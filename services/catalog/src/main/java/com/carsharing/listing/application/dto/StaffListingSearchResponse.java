package com.carsharing.listing.application.dto;

import java.util.List;

/** A page of the staff listing search, newest first (support v6). */
public record StaffListingSearchResponse(List<StaffListingSummaryResponse> items, int page, int size, long totalItems,
                                         int totalPages) {
}
