package com.carsharing.support.application.listener;

import com.carsharing.media.events.ImageProcessed;
import com.carsharing.media.events.ImageRejected;
import com.carsharing.support.application.service.ISupportImageService;
import com.carsharing.support.domain.enums.ImageUploaderKind;
import com.carsharing.support.domain.model.ImageUrls;
import com.carsharing.support.domain.model.SupportImageId;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Reacts to Media events: keeps Media's answers about public images and who uploaded them (renters, hosts and
 * staff), so a case's thread shows its photos without calling Media and an author shows only their own. Private
 * images are of no interest here.
 */
@Component("supportMediaEventsListener")
@RequiredArgsConstructor
public class MediaEventsListener {

    private static final String PUBLIC = "PUBLIC";

    private final ISupportImageService imageService;

    @ApplicationModuleListener
    void on(ImageProcessed event) {
        Optional<ImageUploaderKind> uploader = uploaderOf(event.uploaderKind());
        if (uploader.isEmpty() || !PUBLIC.equals(event.access())) {
            return;
        }
        Map<String, String> urls = event.variants().stream()
                .filter(variant -> Objects.nonNull(variant.url()))
                .collect(Collectors.toMap(ImageProcessed.Variant::name, ImageProcessed.Variant::url,
                        (first, second) -> first));
        imageService.imageProcessed(new SupportImageId(event.imageId()), uploader.get(), event.uploaderId(),
                event.specVersion(),
                new ImageUrls(urls.get("thumbnail"), urls.get("small"), urls.get("medium"), urls.get("large")));
    }

    @ApplicationModuleListener
    void on(ImageRejected event) {
        uploaderOf(event.uploaderKind()).ifPresent(uploader ->
                imageService.imageRejected(new SupportImageId(event.imageId()), uploader, event.uploaderId()));
    }

    private static Optional<ImageUploaderKind> uploaderOf(String kind) {
        return Arrays.stream(ImageUploaderKind.values()).filter(value -> value.name().equals(kind)).findFirst();
    }
}
