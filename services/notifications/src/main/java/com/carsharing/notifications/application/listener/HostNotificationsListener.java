package com.carsharing.notifications.application.listener;

import com.carsharing.hosts.events.HostEmailChangeRequested;
import com.carsharing.hosts.events.HostEmailChanged;
import com.carsharing.hosts.events.HostPasswordChanged;
import com.carsharing.hosts.events.HostActivated;
import com.carsharing.hosts.events.HostRegistered;
import com.carsharing.hosts.events.HostReinstated;
import com.carsharing.hosts.events.HostSuspended;
import com.carsharing.hosts.events.HostTerminated;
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
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.modulith.events.ApplicationModuleListener;
import org.springframework.stereotype.Component;

/**
 * Emails hosts about their account. One email per listener method, so a retry never sends another one twice.
 */
@Component
@RequiredArgsConstructor
public class HostNotificationsListener {

    /** Where a host appeals a suspension or termination (main app, support v6). */
    private static final String APPEAL_PATH = "/host/appeal";
    private static final DateTimeFormatter MOMENT = DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.ENGLISH);

    private final INotificationService notificationService;
    private final NotificationProperties properties;

    @ApplicationModuleListener
    void on(HostRegistered event) {
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.WELCOME_HOST, Map.of());
    }

    @ApplicationModuleListener
    void on(HostActivated event) {
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.HOST_ACTIVATED, Map.of());
    }

    @ApplicationModuleListener
    void on(HostSuspended event) {
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.ACCOUNT_SUSPENDED,
                AccountRestrictionEmails.model(event.reason(), event.statement(), event.appealUntil(), APPEAL_PATH,
                        properties.zone()));
    }

    @ApplicationModuleListener
    void on(HostTerminated event) {
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.ACCOUNT_TERMINATED,
                AccountRestrictionEmails.model(event.reason(), event.statement(), event.appealUntil(), APPEAL_PATH,
                        properties.zone()));
    }

    @ApplicationModuleListener
    void on(HostReinstated event) {
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.ACCOUNT_REINSTATED,
                Map.of("note", AccountRestrictionEmails.note(event.note())));
    }

    /** The confirmation link goes to the new address, which no account has yet. */
    @ApplicationModuleListener
    void sendConfirmationLink(HostEmailChangeRequested event) {
        notificationService.notifyAt(RecipientKind.HOST, event.hostId(), new Email(event.newEmail()),
                EmailTemplate.EMAIL_CHANGE_VERIFY, Map.of(
                        "newEmail", event.newEmail(),
                        "confirmPath", "/host/settings/email-confirmation?token=" + URLEncoder.encode(event.token(), StandardCharsets.UTF_8),
                        "expiresAt", moment(event.expiresAt())));
    }

    /** The current address learns about the request, in case someone else made it. */
    @ApplicationModuleListener
    void noticeToCurrentAddress(HostEmailChangeRequested event) {
        notificationService.notifyAt(RecipientKind.HOST, event.hostId(), new Email(event.oldEmail()),
                EmailTemplate.EMAIL_CHANGE_REQUESTED_NOTICE, Map.of("newEmail", event.newEmail(),
                        "settingsPath", "/host/settings/profile"));
    }

    /** The old address learns that the account moved away from it. */
    @ApplicationModuleListener
    void on(HostEmailChanged event) {
        notificationService.notifyAt(RecipientKind.HOST, event.hostId(), new Email(event.oldEmail()),
                EmailTemplate.EMAIL_CHANGED_NOTICE, Map.of("newEmail", event.newEmail()));
    }

    @ApplicationModuleListener
    void on(HostPasswordChanged event) {
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.PASSWORD_CHANGED,
                Map.of("settingsPath", "/host/settings/security"));
    }

    private String moment(Instant instant) {
        return MOMENT.format(instant.atZone(properties.zone())) + " (" + properties.zone().getId() + ")";
    }
}
