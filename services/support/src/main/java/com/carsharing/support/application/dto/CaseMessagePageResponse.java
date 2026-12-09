package com.carsharing.support.application.dto;

import java.util.List;

/** A page of a thread, oldest to newest; {@code hasMore}: older entries exist before {@code oldestSequence}. */
public record CaseMessagePageResponse(List<CaseMessageResponse> messages, boolean hasMore, Long oldestSequence) {
}
