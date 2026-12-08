package com.carsharing.booking.application.listener;

import com.carsharing.booking.application.service.ITripHostService;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.hosts.events.HostPublicProfileChanged;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Keeps what renters see of their trip's host (first name, profile photo) from Hosts' events. Besides
 * {@code HostTerminated} ({@link TerminatedAccountsListener}), the only Hosts event Booking listens to; who may list and
 * book still comes from Listing and Renters. Asynchronous, after the Hosts
 * transaction commits; retried.
 */
@Component("bookingHostsEventsListener")
@RequiredArgsConstructor
public class HostsEventsListener {

    private final ITripHostService tripHostService;

    @ApplicationModuleListener
    void on(HostPublicProfileChanged event) {
        tripHostService.publicProfileChanged(new HostId(event.hostId()), event.firstName(),
                event.photoThumbnailUrl(), event.occurredAt());
    }
}
