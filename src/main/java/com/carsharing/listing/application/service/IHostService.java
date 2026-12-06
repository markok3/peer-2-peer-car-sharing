package com.carsharing.listing.application.service;

import com.carsharing.listing.domain.model.HostId;

/**
 * Keeps Listing's view of hosts in step with the Hosts module.
 */
public interface IHostService {

    /**
     * Idempotent: an event delivered twice changes nothing the second time.
     */
    void enroll(HostId hostId);

    /**
     * A suspended or closed host account can no longer list cars: their active listings are delisted.
     */
    void deactivate(HostId hostId);
}
