package com.carsharing.media.application.dto;

import com.carsharing.media.domain.enums.ImageAccess;
import java.util.List;
import java.util.UUID;

/**
 * An image and, once it is {@code READY}, the URLs of its variants. A public image's URLs are permanent (CDN) and may
 * be stored; a private image's URLs are presigned and expire (see {@code app.media.download-url-ttl}), so ask again
 * rather than storing them.
 *
 * @param status AWAITING_UPLOAD, UPLOADED (being processed), READY or REJECTED
 */
public record ImageResponse(
        UUID id,
        String status,
        ImageAccess access,
        Integer width,
        Integer height,
        List<ImageVariantResponse> variants,
        String rejectionReason
) {
}
