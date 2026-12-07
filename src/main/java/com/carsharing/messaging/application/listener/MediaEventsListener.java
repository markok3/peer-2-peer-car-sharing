package com.carsharing.messaging.application.listener;

import com.carsharing.media.events.ImageProcessed;
import com.carsharing.media.events.ImageRejected;
import com.carsharing.messaging.application.service.IParticipantImageService;
import com.carsharing.messaging.domain.enums.ParticipantRole;
import com.carsharing.messaging.domain.model.Actor;
import com.carsharing.messaging.domain.model.ImageId;
import com.carsharing.messaging.domain.model.ImageUrls;
import java.util.Arrays;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Reacts to Media events: keeps the permanent URLs of the public images renters and hosts uploaded, so messages show
 * their photos without calling Media. Translates Media's event into Messaging's own values. Staff images and private
 * images are of no interest here.
 */
@Component("messagingMediaEventsListener")
@RequiredArgsConstructor
public class MediaEventsListener {

    private static final String PUBLIC = "PUBLIC";

    private final IParticipantImageService participantImageService;

    @ApplicationModuleListener
    void on(ImageProcessed event) {
        if (!PUBLIC.equals(event.access())) {
            return;
        }
        roleOf(event.uploaderKind()).ifPresent(role -> {
            Map<String, String> urls = event.variants().stream()
                    .filter(variant -> Objects.nonNull(variant.url()))
                    .collect(Collectors.toMap(ImageProcessed.Variant::name, ImageProcessed.Variant::url,
                            (first, second) -> first));
            participantImageService.imageProcessed(new ImageId(event.imageId()), new Actor(role, event.uploaderId()),
                    event.specVersion(), event.width(), event.height(),
                    new ImageUrls(urls.get("thumbnail"), urls.get("small"), urls.get("medium"), urls.get("large")));
        });
    }

    @ApplicationModuleListener
    void on(ImageRejected event) {
        roleOf(event.uploaderKind()).ifPresent(role -> participantImageService.imageRejected(
                new ImageId(event.imageId()), new Actor(role, event.uploaderId())));
    }

    private static Optional<ParticipantRole> roleOf(String uploaderKind) {
        return Arrays.stream(ParticipantRole.values()).filter(role -> role.name().equals(uploaderKind)).findFirst();
    }
}
