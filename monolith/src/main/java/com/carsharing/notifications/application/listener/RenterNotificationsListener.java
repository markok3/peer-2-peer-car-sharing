package com.carsharing.notifications.application.listener;

import com.carsharing.renters.events.RenterEmailChangeRequested;
import com.carsharing.renters.events.RenterEmailChanged;
import com.carsharing.renters.events.RenterPasswordChanged;
import com.carsharing.notifications.EmailTemplate;
import com.carsharing.notifications.application.service.INotificationService;
import com.carsharing.notifications.application.config.NotificationProperties;
import com.carsharing.notifications.domain.enums.RecipientKind;
import com.carsharing.shared.domain.Email;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import com.carsharing.renters.events.DriverLicenseVerified;
import com.carsharing.renters.events.LicenseCheckNeedsRetry;
import com.carsharing.renters.events.RenterRegistered;
import com.carsharing.renters.events.RenterReinstated;
import com.carsharing.renters.events.RenterSuspended;
import com.carsharing.renters.events.RenterTerminated;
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

    /** Where a renter appeals a suspension or termination (main app, support v6). */
    private static final String APPEAL_PATH = "/appeal";
    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH);

    private final INotificationService notificationService;
    private final NotificationProperties properties;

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
                AccountRestrictionEmails.model(event.reason(), event.statement(), event.appealUntil(), APPEAL_PATH,
                        properties.zone()));
    }

    @ApplicationModuleListener
    void on(RenterTerminated event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.ACCOUNT_TERMINATED,
                AccountRestrictionEmails.model(event.reason(), event.statement(), event.appealUntil(), APPEAL_PATH,
                        properties.zone()));
    }

    @ApplicationModuleListener
    void on(RenterReinstated event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.ACCOUNT_REINSTATED,
                Map.of("note", AccountRestrictionEmails.note(event.note())));
    }

    /** The confirmation link goes to the new address, which no account has yet. */
    @ApplicationModuleListener
    void sendConfirmationLink(RenterEmailChangeRequested event) {
        notificationService.notifyAt(RecipientKind.RENTER, event.renterId(), new Email(event.newEmail()),
                EmailTemplate.EMAIL_CHANGE_VERIFY, Map.of(
                        "newEmail", event.newEmail(),
                        "confirmPath", "/account/email-confirmation?token=" + URLEncoder.encode(event.token(), StandardCharsets.UTF_8),
                        "expiresAt", moment(event.expiresAt())));
    }

    /** The current address learns about the request, in case someone else made it. */
    @ApplicationModuleListener
    void noticeToCurrentAddress(RenterEmailChangeRequested event) {
        notificationService.notifyAt(RecipientKind.RENTER, event.renterId(), new Email(event.oldEmail()),
                EmailTemplate.EMAIL_CHANGE_REQUESTED_NOTICE, Map.of("newEmail", event.newEmail(),
                        "settingsPath", "/account/profile"));
    }

    /** The old address learns that the account moved away from it. */
    @ApplicationModuleListener
    void on(RenterEmailChanged event) {
        notificationService.notifyAt(RecipientKind.RENTER, event.renterId(), new Email(event.oldEmail()),
                EmailTemplate.EMAIL_CHANGED_NOTICE, Map.of("newEmail", event.newEmail()));
    }

    @ApplicationModuleListener
    void on(RenterPasswordChanged event) {
        notificationService.notify(RecipientKind.RENTER, event.renterId(), EmailTemplate.PASSWORD_CHANGED,
                Map.of("settingsPath", "/account/security"));
    }

    private String moment(Instant instant) {
        return MOMENT.format(instant.atZone(properties.zone())) + " (" + properties.zone().getId() + ")";
    }
}
