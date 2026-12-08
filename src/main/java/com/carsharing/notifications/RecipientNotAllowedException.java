package com.carsharing.notifications;

/**
 * The provider's account may not send to this recipient, so every retry fails the same way. Today only a Twilio
 * trial account raises it: a trial texts only numbers verified in the Twilio console (Twilio error 21608).
 */
public class RecipientNotAllowedException extends NotificationDeliveryException {

    public RecipientNotAllowedException(String message, Throwable cause) {
        super(message, true, cause);
    }
}
