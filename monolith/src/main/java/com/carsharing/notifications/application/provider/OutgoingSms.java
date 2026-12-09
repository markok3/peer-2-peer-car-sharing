package com.carsharing.notifications.application.provider;

/**
 * A rendered text message, ready for a provider.
 *
 * @param to   the mobile number in international format ({@code +38970123456})
 * @param text the message; keep it short and in plain characters (GSM-7), or it is split into more, pricier parts
 */
public record OutgoingSms(String to, String text) {
}
