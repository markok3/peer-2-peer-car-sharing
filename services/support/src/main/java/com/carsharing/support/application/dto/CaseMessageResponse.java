package com.carsharing.support.application.dto;

import com.carsharing.support.domain.enums.EntryAuthor;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * A message of a request's thread as the requester sees it; agents are shown by their first name. {@code text} is
 * {@code null} for photos only.
 */
public record CaseMessageResponse(UUID id, long sequence, EntryAuthor author, String authorName, String text,
                                  Instant writtenAt, List<CasePhotoResponse> photos) {
}
