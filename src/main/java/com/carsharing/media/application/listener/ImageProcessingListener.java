package com.carsharing.media.application.listener;

import com.carsharing.media.application.service.IImageProcessingService;
import com.carsharing.media.domain.event.ImageReprocessingRequested;
import com.carsharing.media.domain.event.ImageUploaded;
import com.carsharing.media.domain.model.ImageId;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Media's own events start the processing, asynchronously and after the upload's transaction committed, so the
 * client's request never waits for resizing. The event publication registry keeps the event until processing
 * succeeds: a failure (storage down) leaves it incomplete and it is delivered again.
 */
@Component
@RequiredArgsConstructor
public class ImageProcessingListener {

    private final IImageProcessingService processingService;

    @ApplicationModuleListener
    void on(ImageUploaded event) {
        processingService.process(new ImageId(event.imageId()));
    }

    @ApplicationModuleListener
    void on(ImageReprocessingRequested event) {
        processingService.process(new ImageId(event.imageId()));
    }
}
