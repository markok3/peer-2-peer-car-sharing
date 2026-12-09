package com.carsharing.messaging.application.dto;

import java.util.UUID;

/**
 * A photo in a message.
 *
 * @param status {@code PROCESSING} (Media's answer is on its way, no URLs yet), {@code READY} or {@code REJECTED}
 *               (Media could not use the file, no URLs)
 * @param width  width of the full image in pixels; 0 until it is ready
 * @param height height of the full image in pixels; 0 until it is ready
 */
public record MessagePhotoResponse(UUID imageId, String status, int width, int height, String thumbnailUrl,
                                   String smallUrl, String mediumUrl, String largeUrl) {
}
