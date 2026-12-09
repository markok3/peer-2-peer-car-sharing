package com.carsharing.notifications.application.provider;

/**
 * A rendered email, ready for a provider.
 */
public record OutgoingEmail(String to, String subject, String text) {
}
