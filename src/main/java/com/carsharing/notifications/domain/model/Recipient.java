package com.carsharing.notifications.domain.model;

import com.carsharing.shared.domain.Email;
import com.carsharing.shared.domain.Guard;
import java.util.Objects;

/**
 * Notifications' view of the person a message goes to, looked up when it is sent and never stored.
 */
public record Recipient(Email email, String firstName) {

    public Recipient {
        Objects.requireNonNull(email, "email must not be null");
        firstName = Guard.notBlank(firstName, "firstName");
    }
}
