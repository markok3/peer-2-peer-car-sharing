package com.carsharing.notifications.application.provider;

import com.carsharing.notifications.NotificationDeliveryException;
import java.util.Optional;

/**
 * Hands a rendered email to one email provider. Exactly one is active, chosen by
 * {@code app.notifications.email.provider}; implementations live in {@code notifications.infrastructure.provider}.
 * A new provider is a new implementation, nothing else changes.
 */
public interface IEmailProvider {

    /**
     * @return the provider's id of the message, when it gives one
     * @throws NotificationDeliveryException when the provider did not accept it
     */
    Optional<String> send(OutgoingEmail email);
}
