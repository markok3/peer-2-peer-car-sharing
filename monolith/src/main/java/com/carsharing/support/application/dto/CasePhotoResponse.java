package com.carsharing.support.application.dto;

import com.carsharing.support.domain.enums.PhotoStatus;
import java.util.UUID;

/**
 * A photo in a case's thread: {@code PROCESSING} until Media finished it (the thread is read again every few
 * seconds), {@code READY} with its permanent URLs, or {@code REJECTED} (never shown).
 */
public record CasePhotoResponse(UUID imageId, PhotoStatus status, String thumbnailUrl, String largeUrl) {
}
