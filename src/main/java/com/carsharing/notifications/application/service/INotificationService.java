package com.carsharing.notifications.application.service;

import com.carsharing.notifications.EmailTemplate;
import com.carsharing.notifications.domain.enums.RecipientKind;
import java.util.Map;
import java.util.UUID;

/**
 * Tells one account about something: looks up how to reach it, fills the template and sends the email.
 * Stores nothing.
 */
public interface INotificationService {

    /**
     * @param model the template's values; {@code firstName} and {@code appUrl} are added here
     * @throws com.carsharing.notifications.NotificationDeliveryException on a failure worth retrying (the caller's
     *         event publication then stays incomplete and is handled again); permanent failures are logged, not thrown
     */
    void notify(RecipientKind kind, UUID accountId, EmailTemplate template, Map<String, String> model);
}
