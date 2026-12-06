package com.carsharing.booking.application.listener;

import com.carsharing.booking.application.service.IRenterService;
import com.carsharing.booking.domain.model.RenterId;
import com.carsharing.renters.events.DriverLicenseSubmitted;
import com.carsharing.renters.events.DriverLicenseVerified;
import com.carsharing.renters.events.RenterClosed;
import com.carsharing.renters.events.RenterSuspended;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Reacts to Renters events: who may book, and until when.
 * Hosts are of no interest to Booking (the host comes with each listing's calendar).
 */
@Component
@RequiredArgsConstructor
public class RentersEventsListener {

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
    void on(RenterSuspended event) {
        renterService.deactivated(new RenterId(event.renterId()));
    }

    @ApplicationModuleListener
    void on(RenterClosed event) {
        renterService.deactivated(new RenterId(event.renterId()));
    }
}
