package com.carsharing.hosts.application.job;

import com.carsharing.hosts.application.service.IHostAccountService;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * On startup, publishes {@code HostPublicProfileChanged} once for every host account that never did (accounts opened
 * before the event existed), so Listing, Booking and Messaging fill their copies of hosts' names and photos. Each host
 * in its own transaction; after the first run there is nothing left to do.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PublicProfileBackfillJob {

    private final IHostAccountService hostAccountService;

    @EventListener(ApplicationReadyEvent.class)
    public void shareUnsharedPublicProfiles() {
        List<UUID> hostIds = hostAccountService.hostsWithUnsharedPublicProfile();
        if (hostIds.isEmpty()) {
            return;
        }
        log.info("Sharing the public profile of {} host accounts opened before it was published", hostIds.size());
        hostIds.forEach(hostId -> {
            try {
                hostAccountService.shareUnsharedPublicProfile(hostId);
            } catch (RuntimeException e) {
                log.warn("Could not share the public profile of host {}; trying again on the next start", hostId, e);
            }
        });
    }
}
