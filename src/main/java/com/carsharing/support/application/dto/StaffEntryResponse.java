package com.carsharing.support.application.dto;

import com.carsharing.support.domain.enums.EntryAuthor;
import com.carsharing.support.domain.enums.EntryVisibility;
import java.time.Instant;
import java.util.UUID;

/** An entry of a case's thread as staff see it, notes included. */
public record StaffEntryResponse(UUID id, long sequence, EntryAuthor author, UUID authorId, String authorName,
                                 EntryVisibility visibility, String text, Instant writtenAt) {
}
