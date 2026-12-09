package com.carsharing.inspections.application.listener;

import com.carsharing.inspections.application.service.IRenterImageService;
import com.carsharing.inspections.domain.model.ImageId;
import com.carsharing.inspections.domain.model.ImageUrls;
import com.carsharing.inspections.domain.model.RenterId;
import com.carsharing.media.events.ImageProcessed;
import com.carsharing.media.events.ImageRejected;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Reacts to Media events: keeps the permanent URLs of the public images renters uploaded, so inspections show their
 * photos without calling Media. Translates Media's event into Trip inspections' own values. Images of hosts and
 * staff, and private images, are of no interest here.
 */
@Component("inspectionsMediaEventsListener")
@RequiredArgsConstructor
public class MediaEventsListener {

    private static final String RENTER = "RENTER";
    private static final String PUBLIC = "PUBLIC";

    private final IRenterImageService renterImageService;

    @ApplicationModuleListener
    void on(ImageProcessed event) {
        if (!RENTER.equals(event.uploaderKind()) || !PUBLIC.equals(event.access())) {
            return;
        }
        Map<String, String> urls = event.variants().stream()
                .filter(variant -> Objects.nonNull(variant.url()))
                .collect(Collectors.toMap(ImageProcessed.Variant::name, ImageProcessed.Variant::url,
                        (first, second) -> first));
        renterImageService.imageProcessed(new ImageId(event.imageId()), new RenterId(event.uploaderId()),
                event.specVersion(),
                new ImageUrls(urls.get("thumbnail"), urls.get("small"), urls.get("medium"), urls.get("large")));
    }

    @ApplicationModuleListener
    void on(ImageRejected event) {
        if (RENTER.equals(event.uploaderKind())) {
            renterImageService.imageRejected(new ImageId(event.imageId()), new RenterId(event.uploaderId()));
        }
    }
}
