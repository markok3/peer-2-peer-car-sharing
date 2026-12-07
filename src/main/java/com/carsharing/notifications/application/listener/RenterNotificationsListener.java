package com.carsharing.notifications.application.listener;

import com.carsharing.notifications.EmailTemplate;
import com.carsharing.notifications.application.service.INotificationService;
import com.carsharing.notifications.domain.enums.RecipientKind;
import com.carsharing.renters.events.DriverLicenseVerified;
import com.carsharing.renters.events.LicenseCheckNeedsRetry;
import com.carsharing.renters.events.RenterRegistered;
import com.carsharing.renters.events.RenterSuspended;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Emails renters about their account. One email per listener method, so a retry never sends another one twice.
 */
@Component
@RequiredArgsConstructor
public class RenterNotificationsListener {

    private final INotificationService notificationService;

    @ApplicationModuleListener
    void on(RenterRegistered event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.WELCOME_RENTER, Map.of());
    }

    @ApplicationModuleListener
    void on(DriverLicenseVerified event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.DRIVER_LICENSE_VERIFIED,
                Map.of("licenseExpiresOn", event.licenseExpiresOn().toString()));
    }

    @ApplicationModuleListener
    void on(LicenseCheckNeedsRetry event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.LICENSE_CHECK_RETRY,
                Map.of("hint", event.hint()));
    }

    @ApplicationModuleListener
    void on(RenterSuspended event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.ACCOUNT_SUSPENDED,
                Map.of());
    }
}
