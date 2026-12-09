package com.carsharing.messaging.application.listener;

import com.carsharing.messaging.application.service.IParticipantImageService;
import com.carsharing.messaging.domain.enums.ParticipantRole;
import com.carsharing.messaging.domain.event.ParticipantImageChanged;
import com.carsharing.messaging.domain.model.Actor;
import com.carsharing.messaging.domain.model.ImageId;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Messaging's own event: once its copy of an image is committed, messages sent before it knew the image are pushed
 * again with the photo as it is now.
 */
@Component("messagingParticipantImagesListener")
@RequiredArgsConstructor
public class ParticipantImagesListener {

    private final IParticipantImageService participantImageService;

    @ApplicationModuleListener
    void on(ParticipantImageChanged event) {
        participantImageService.imageKnown(new ImageId(event.imageId()),
                new Actor(ParticipantRole.valueOf(event.uploaderRole()), event.uploaderId()));
    }
}
