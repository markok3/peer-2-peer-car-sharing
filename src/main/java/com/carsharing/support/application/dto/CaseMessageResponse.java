package com.carsharing.support.application.dto;

import com.carsharing.support.domain.enums.EntryAuthor;
import java.time.Instant;
import java.util.UUID;

/** A message of a request's thread as the requester sees it; agents are shown by their first name. */
public record CaseMessageResponse(UUID id, long sequence, EntryAuthor author, String authorName, String text,
                                  Instant writtenAt) {
}
