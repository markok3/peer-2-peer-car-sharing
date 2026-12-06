package com.carsharing.booking.application.listener;

import com.carsharing.accounts.events.DriverLicenseSubmitted;
import com.carsharing.accounts.events.DriverLicenseVerified;
import com.carsharing.accounts.events.RenterDeactivated;
import com.carsharing.booking.application.service.IRenterService;
import com.carsharing.booking.domain.model.RenterId;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Reacts to renter account events from Accounts: who may book, and until when.
 * Host accounts are of no interest to Booking (hosts come with each listing's calendar).
 */
@Component("bookingAccountsEventsListener")
@RequiredArgsConstructor
public class AccountsEventsListener {

    private final IRenterService renterService;

    @ApplicationModuleListener
    void on(DriverLicenseVerified event) {
        renterService.licenseVerified(new RenterId(event.renterId()), event.licenseExpiresOn());
    }

    @ApplicationModuleListener
    void on(DriverLicenseSubmitted event) {
        renterService.licenseSubmitted(new RenterId(event.renterId()));
    }

    @ApplicationModuleListener
    void on(RenterDeactivated event) {
        renterService.deactivated(new RenterId(event.renterId()));
    }
}
