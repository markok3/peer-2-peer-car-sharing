package com.carsharing.hosts.application.dto;

import java.util.List;

/** A page of a staff search of host accounts, newest first (support v6). */
public record HostSearchResponse(List<HostSummaryResponse> items, int page, int size, long totalItems,
                                   int totalPages) {
}
