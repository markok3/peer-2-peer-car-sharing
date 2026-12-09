package com.carsharing.media.application.service;

import com.carsharing.media.application.dto.ReprocessingResponse;
import com.carsharing.media.domain.model.ImageId;

/**
 * Checking, cleaning and resizing images, run by Media's own event listeners (and reprocessing, by staff).
 */
public interface IImageProcessingService {

    /**
     * Makes the master and the variants of a just uploaded image, or new variants of a ready image made with an older
     * specification. Idempotent: an image that needs nothing is left as it is. A file that is not an acceptable image
     * is rejected; a storage failure is thrown, so the event is delivered again.
     */
    void process(ImageId imageId);

    /** Queues ready images made with an older specification for new variants (up to one batch per call). */
    ReprocessingResponse requestReprocessing();
}
