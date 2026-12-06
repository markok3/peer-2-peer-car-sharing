package com.carsharing.listing.application.listener;

import com.carsharing.accounts.events.HostDeactivated;
import com.carsharing.accounts.events.HostRegistered;
import com.carsharing.listing.application.service.IHostService;
import com.carsharing.listing.domain.model.HostId;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Reacts to host account events from Accounts. Renter accounts are of no interest to Listing.
 * Runs asynchronously after the Accounts transaction commits; failed deliveries are retried.
 */
@Component("listingAccountsEventsListener")
@RequiredArgsConstructor
public class AccountsEventsListener {

    private final IHostService hostService;

    @ApplicationModuleListener
    void on(HostRegistered event) {
        hostService.enroll(new HostId(event.hostId()));
    }

    @ApplicationModuleListener
    void on(HostDeactivated event) {
        hostService.deactivate(new HostId(event.hostId()));
    }
}
