package com.carsharing.support.application.dto;

import java.util.List;

public record StaffEntryPageResponse(List<StaffEntryResponse> entries, boolean hasMore, Long oldestSequence) {
}
