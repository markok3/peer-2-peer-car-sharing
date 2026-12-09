package com.carsharing.support.domain.model;

import com.carsharing.support.domain.enums.PhotoStatus;
import java.util.UUID;

/**
 * How one photo of a case entry shows right now (not persisted): worked out from the entry's image id and the local
 * copy of Media's answer, so the message and Media's answer may arrive in either order.
 *
 * @param thumbnailUrl {@code null} unless ready
 * @param largeUrl     {@code null} unless ready
 */
public record ShownPhoto(UUID imageId, PhotoStatus status, String thumbnailUrl, String largeUrl) {

    public static ShownPhoto processing(UUID imageId) {
        return new ShownPhoto(imageId, PhotoStatus.PROCESSING, null, null);
    }

    public static ShownPhoto rejected(UUID imageId) {
        return new ShownPhoto(imageId, PhotoStatus.REJECTED, null, null);
    }
}
