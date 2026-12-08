package com.carsharing.listing.application.listener;

import com.carsharing.hosts.events.HostActivated;
import com.carsharing.hosts.events.HostClosed;
import com.carsharing.hosts.events.HostPublicProfileChanged;
import com.carsharing.hosts.events.HostReinstated;
import com.carsharing.hosts.events.HostSuspended;
import com.carsharing.hosts.events.HostTerminated;
import com.carsharing.listing.application.service.IHostService;
import com.carsharing.listing.domain.model.HostId;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Reacts to Hosts events: who may list cars, and what renters see of a host on the car page. Renters are of no interest to Listing.
 * Runs asynchronously after the Hosts transaction commits; failed deliveries are retried.
 */
@Component
@RequiredArgsConstructor
public class HostsEventsListener {

    private final IHostService hostService;

    /** Only an activated host (onboarding finished) may list cars; a merely registered one may not. */
    @ApplicationModuleListener
    void on(HostActivated event) {
        hostService.enroll(new HostId(event.hostId()));
    }

    @ApplicationModuleListener
    void on(HostSuspended event) {
        hostService.deactivate(new HostId(event.hostId()));
    }

    @ApplicationModuleListener
    void on(HostClosed event) {
        hostService.deactivate(new HostId(event.hostId()));
    }

    @ApplicationModuleListener
    void on(HostTerminated event) {
        hostService.deactivate(new HostId(event.hostId()));
    }

    @ApplicationModuleListener
    void on(HostReinstated event) {
        hostService.reinstated(new HostId(event.hostId()));
    }

    @ApplicationModuleListener
    void on(HostPublicProfileChanged event) {
        hostService.publicProfileChanged(new HostId(event.hostId()), event.firstName(), event.photoThumbnailUrl(),
                event.occurredAt());
    }
}
