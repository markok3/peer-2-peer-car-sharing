package com.carsharing.support.application.dto;

import com.carsharing.support.domain.enums.EntryAuthor;
import com.carsharing.support.domain.enums.EntryVisibility;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** An entry of a case's thread as staff see it, notes included; {@code text} is {@code null} for photos only. */
public record StaffEntryResponse(UUID id, long sequence, EntryAuthor author, UUID authorId, String authorName,
                                 EntryVisibility visibility, String text, Instant writtenAt,
                                 List<CasePhotoResponse> photos) {
}
