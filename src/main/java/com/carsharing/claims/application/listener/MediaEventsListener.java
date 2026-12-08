package com.carsharing.claims.application.listener;

import com.carsharing.claims.application.service.IClaimPhotoService;
import com.carsharing.claims.domain.enums.UploaderKind;
import com.carsharing.claims.domain.model.ImageId;
import com.carsharing.claims.domain.model.ImageUrls;
import com.carsharing.media.events.ImageProcessed;
import com.carsharing.media.events.ImageRejected;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Reacts to Media events: keeps Media's answers about public images and who uploaded them, so claims show their
 * photos without calling Media and a host attaches only their own. Private images are of no interest here.
 */
@Component("claimsMediaEventsListener")
@RequiredArgsConstructor
public class MediaEventsListener {

    private static final String PUBLIC = "PUBLIC";

    private final IClaimPhotoService claimPhotoService;

    @ApplicationModuleListener
    void on(ImageProcessed event) {
        Optional<UploaderKind> uploader = uploaderOf(event.uploaderKind());
        if (uploader.isEmpty() || !PUBLIC.equals(event.access())) {
            return;
        }
        Map<String, String> urls = event.variants().stream()
                .filter(variant -> Objects.nonNull(variant.url()))
                .collect(Collectors.toMap(ImageProcessed.Variant::name, ImageProcessed.Variant::url,
                        (first, second) -> first));
        claimPhotoService.imageProcessed(new ImageId(event.imageId()), uploader.get(), event.uploaderId(),
                event.specVersion(),
                new ImageUrls(urls.get("thumbnail"), urls.get("small"), urls.get("medium"), urls.get("large")));
    }

    @ApplicationModuleListener
    void on(ImageRejected event) {
        uploaderOf(event.uploaderKind()).ifPresent(uploader ->
                claimPhotoService.imageRejected(new ImageId(event.imageId()), uploader, event.uploaderId()));
    }

    private static Optional<UploaderKind> uploaderOf(String kind) {
        return Arrays.stream(UploaderKind.values()).filter(value -> value.name().equals(kind)).findFirst();
    }
}
