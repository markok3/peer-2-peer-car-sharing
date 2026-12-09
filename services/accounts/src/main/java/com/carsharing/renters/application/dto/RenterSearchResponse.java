package com.carsharing.renters.application.dto;

import java.util.List;

/** A page of a staff search of renter accounts, newest first (support v6). */
public record RenterSearchResponse(List<RenterSummaryResponse> items, int page, int size, long totalItems,
                                   int totalPages) {
}
