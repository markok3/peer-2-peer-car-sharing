package com.carsharing.notifications.application.provider;

import com.carsharing.notifications.NotificationDeliveryException;
import java.util.Optional;

/**
 * Hands a rendered text message (SMS) to one SMS provider. Exactly one is active, chosen by
 * {@code app.notifications.sms.provider} ({@code log} or {@code twilio}); implementations live in
 * {@code notifications.infrastructure}. A new provider is a new implementation, nothing else changes.
 */
public interface ISmsProvider {

    /**
     * @return the provider's id of the message, when it gives one
     * @throws NotificationDeliveryException when the provider did not accept it
     */
    Optional<String> send(OutgoingSms sms);
}
