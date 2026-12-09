package com.carsharing.messaging.application.service;

import java.time.Instant;
import java.util.UUID;

/**
 * Keeps Messaging's copies of participants' profile photos in step with the modules that own the accounts.
 * Called only by event listeners; idempotent.
 */
public interface IParticipantPhotoService {

    /** Hosts published a host's photo ({@code null}: no photo). An older event changes nothing. */
    void hostPhotoChanged(UUID hostId, String thumbnailUrl, Instant changedAt);
}
