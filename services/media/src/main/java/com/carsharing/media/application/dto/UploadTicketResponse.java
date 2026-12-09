package com.carsharing.media.application.dto;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;

/**
 * Permission to upload one file: send it with {@code method} to {@code uploadUrl} with exactly these
 * {@code headers}, before {@code expiresAt}; then complete it with {@code POST /api/v1/media/images/{imageId}/completion}.
 */
public record UploadTicketResponse(
        UUID imageId,
        String uploadUrl,
        String method,
        Map<String, String> headers,
        Instant expiresAt
) {
}
