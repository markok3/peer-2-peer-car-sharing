package com.carsharing.booking.application.service;

import com.carsharing.booking.domain.model.HostId;
import java.time.Instant;

/**
 * Keeps Booking's copies of hosts' public profiles (first name, photo thumbnail) in step with Hosts, for the renter's
 * trips. Called only by event listeners; idempotent.
 */
public interface ITripHostService {

    /** Hosts published what renters may see of a host. An older event changes nothing. */
    void publicProfileChanged(HostId hostId, String firstName, String photoThumbnailUrl, Instant changedAt);
}
