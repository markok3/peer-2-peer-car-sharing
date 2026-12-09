package com.carsharing.messaging.application.listener;

import com.carsharing.hosts.events.HostPublicProfileChanged;
import com.carsharing.messaging.application.service.IParticipantPhotoService;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Keeps hosts' profile photos for the inbox and the chat, from Hosts' events. Names still come from
 * {@code IParticipantDirectory} with each booking. Asynchronous, after the Hosts transaction commits; retried.
 */
@Component
@RequiredArgsConstructor
public class HostPhotosListener {

    private final IParticipantPhotoService photoService;

    @ApplicationModuleListener
    void on(HostPublicProfileChanged event) {
        photoService.hostPhotoChanged(event.hostId(), event.photoThumbnailUrl(), event.occurredAt());
    }
}
