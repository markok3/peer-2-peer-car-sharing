package com.carsharing.listing.application.service.impl;

import com.carsharing.listing.application.service.IHostService;
import com.carsharing.listing.domain.model.Host;
import com.carsharing.listing.domain.model.HostId;
import com.carsharing.listing.domain.model.Listing;
import com.carsharing.listing.domain.repository.HostRepository;
import com.carsharing.listing.domain.repository.ListingRepository;
import com.carsharing.shared.application.DomainEventPublisher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Keeps Listing's view of hosts in step with Accounts.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class HostServiceImpl implements IHostService {

    private final HostRepository hosts;
    private final ListingRepository listings;
    private final DomainEventPublisher events;

    /**
     * Idempotent: an event delivered twice changes nothing the second time.
     */
    @Override
    public void enroll(HostId hostId) {
        Host host = hosts.findById(hostId).orElseGet(() -> Host.enroll(hostId));
        if (!host.isActive()) {
            host.reactivate();
        }
        hosts.save(host);
    }

    /**
     * A deactivated host account can no longer list cars: their active listings are delisted.
     */
    @Override
    public void deactivate(HostId hostId) {
        hosts.findById(hostId).ifPresent(host -> {
            host.deactivate();
            hosts.save(host);
            for (Listing listing : listings.findByHostId(hostId)) {
                if (listing.isActive()) {
                    listing.delist();
                    listings.save(listing);
                    events.publishEventsOf(listing);
                }
            }
        });
    }
}
