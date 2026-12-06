package com.carsharing.notifications.application.listener;

import com.carsharing.hosts.events.HostActivated;
import com.carsharing.hosts.events.HostRegistered;
import com.carsharing.hosts.events.HostSuspended;
import com.carsharing.notifications.EmailTemplate;
import com.carsharing.notifications.application.service.INotificationService;
import com.carsharing.notifications.domain.enums.RecipientKind;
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

    private final INotificationService notificationService;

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
        notificationService.notify(RecipientKind.HOST, event.hostId(), EmailTemplate.ACCOUNT_SUSPENDED, Map.of());
    }
}
