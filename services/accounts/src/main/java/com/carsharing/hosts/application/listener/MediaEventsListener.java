package com.carsharing.hosts.application.listener;

import com.carsharing.hosts.application.service.IHostAccountService;
import com.carsharing.hosts.domain.model.HostId;
import com.carsharing.hosts.domain.model.ImageId;
import com.carsharing.hosts.domain.model.ImageUrls;
import com.carsharing.media.events.ImageProcessed;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Reacts to Media events: keeps the permanent URLs of the public images hosts uploaded, so a host account can take
 * one as its profile photo and show it without calling Media. Translates Media's event into Hosts' own values.
 * Images of renters and staff, and private images, are of no interest to Hosts.
 */
@Component("hostsMediaEventsListener")
@RequiredArgsConstructor
public class MediaEventsListener {

    private static final String HOST = "HOST";
    private static final String PUBLIC = "PUBLIC";

    private final IHostAccountService hostAccountService;

    @ApplicationModuleListener
    void on(ImageProcessed event) {
        if (!HOST.equals(event.uploaderKind()) || !PUBLIC.equals(event.access())) {
            return;
        }
        Map<String, String> urls = event.variants().stream()
                .filter(variant -> Objects.nonNull(variant.url()))
                .collect(Collectors.toMap(ImageProcessed.Variant::name, ImageProcessed.Variant::url,
                        (first, second) -> first));
        hostAccountService.imageProcessed(new ImageId(event.imageId()), new HostId(event.uploaderId()),
                event.specVersion(),
                new ImageUrls(urls.get("thumbnail"), urls.get("small"), urls.get("medium"), urls.get("large")));
    }
}
