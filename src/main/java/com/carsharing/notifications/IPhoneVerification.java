package com.carsharing.notifications;

import com.carsharing.shared.domain.PhoneNumber;

/**
 * Proves that a person controls a phone number: a one-time code is sent to it by SMS and checked when the person
 * types it in. A capability only: whether a number must be verified is a rule of the module that owns the profile.
 * Keycloak is not involved.
 * <p>
 * Shaped after verification services such as Twilio Verify (the provider generates, sends, stores and expires the
 * code), so a provider is one implementation. Today only the log-only development implementation exists
 * ({@code app.notifications.phone-verification.provider=log}).
 */
public interface IPhoneVerification {

    /**
     * Sends a new one-time code to the number; an earlier code for the same number stops working.
     *
     * @throws NotificationDeliveryException when the code could not be sent
     */
    void sendCode(PhoneNumber phoneNumber);

    /** Whether the code is the latest one sent to the number and has not expired. A correct code works only once. */
    boolean checkCode(PhoneNumber phoneNumber, String code);
}
