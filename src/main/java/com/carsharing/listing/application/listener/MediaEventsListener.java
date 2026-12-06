package com.carsharing.listing.application.listener;

import com.carsharing.listing.application.service.IHostService;
import com.carsharing.listing.domain.model.HostId;
import com.carsharing.listing.domain.model.ImageId;
import com.carsharing.listing.domain.model.ImageUrls;
import com.carsharing.media.events.ImageProcessed;
import com.carsharing.media.events.ImageRejected;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Reacts to Media events: keeps the permanent URLs of the public images hosts uploaded, so listings show their
 * photos without calling Media. Translates Media's event into Listing's own values. Images of renters and staff,
 * and private images, are of no interest to Listing.
 */
@Component("listingMediaEventsListener")
@RequiredArgsConstructor
public class MediaEventsListener {

    private static final String HOST = "HOST";
    private static final String PUBLIC = "PUBLIC";

    private final IHostService hostService;

    @ApplicationModuleListener
    void on(ImageProcessed event) {
        if (!HOST.equals(event.uploaderKind()) || !PUBLIC.equals(event.access())) {
            return;
        }
        Map<String, String> urls = event.variants().stream()
                .filter(variant -> Objects.nonNull(variant.url()))
                .collect(Collectors.toMap(ImageProcessed.Variant::name, ImageProcessed.Variant::url,
                        (first, second) -> first));
        hostService.imageProcessed(new ImageId(event.imageId()), new HostId(event.uploaderId()), event.specVersion(),
                new ImageUrls(urls.get("thumbnail"), urls.get("small"), urls.get("medium"), urls.get("large")));
    }

    @ApplicationModuleListener
    void on(ImageRejected event) {
        if (HOST.equals(event.uploaderKind())) {
            hostService.imageRejected(new ImageId(event.imageId()), new HostId(event.uploaderId()));
        }
    }
}
