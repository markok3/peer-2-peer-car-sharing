package com.carsharing.shared.audit;

import java.util.List;

/** A page of the staff audit log, newest first. */
public record StaffActionPageResponse(List<StaffActionResponse> items, int page, int size, long totalItems,
                                      int totalPages) {
}
