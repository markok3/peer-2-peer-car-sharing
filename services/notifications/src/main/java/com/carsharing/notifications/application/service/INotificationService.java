package com.carsharing.notifications.application.service;

import com.carsharing.notifications.EmailTemplate;
import com.carsharing.notifications.application.enums.SmsTemplate;
import com.carsharing.notifications.domain.enums.RecipientKind;
import com.carsharing.shared.domain.Email;
import java.util.Map;
import java.util.UUID;

/**
 * Tells one account about something: looks up how to reach it, fills the template and sends the email or the text
 * message. Stores nothing.
 */
public interface INotificationService {

    /**
     * @param model the template's values; {@code firstName} and {@code appUrl} are added here
     * @throws com.carsharing.notifications.NotificationDeliveryException on a failure worth retrying (the caller's
     *         event publication then stays incomplete and is handled again); permanent failures are logged, not thrown
     */
    void notify(RecipientKind kind, UUID accountId, EmailTemplate template, Map<String, String> model);

    /**
     * Like {@link #notify}, but sends to the given address instead of the account's current one: a new email that is
     * not confirmed yet, or the old one after a change. Still greets the account by its first name.
     */
    void notifyAt(RecipientKind kind, UUID accountId, Email address, EmailTemplate template,
                  Map<String, String> model);

    /**
     * Texts the account's verified mobile number, when it has one and kept trip texts on (Settings → Notifications);
     * otherwise does nothing. Errors as in {@link #notify}.
     *
     * @param model the template's values; {@code firstName} and {@code appUrl} are added here
     */
    void text(RecipientKind kind, UUID accountId, SmsTemplate template, Map<String, String> model);
}
