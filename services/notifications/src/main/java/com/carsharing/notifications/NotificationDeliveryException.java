package com.carsharing.notifications;

import lombok.Getter;

/**
 * A provider did not accept a message. {@code permanent} failures (rejected address, bad credentials, invalid
 * request) will fail again if retried; the others (timeouts, rate limits, provider errors) may succeed later.
 */
@Getter
public class NotificationDeliveryException extends RuntimeException {

    private final boolean permanent;

    public NotificationDeliveryException(String message, boolean permanent, Throwable cause) {
        super(message, cause);
        this.permanent = permanent;
    }

    public static NotificationDeliveryException permanent(String message, Throwable cause) {
        return new NotificationDeliveryException(message, true, cause);
    }

    public static NotificationDeliveryException transientFailure(String message, Throwable cause) {
        return new NotificationDeliveryException(message, false, cause);
    }
}
