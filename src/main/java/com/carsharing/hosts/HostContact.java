package com.carsharing.hosts;

import java.util.UUID;

/**
 * Published language of {@link HostContacts}: plain values only, no domain types.
 *
 * @param tripUpdateEmails   the host wants emails about bookings and trips
 * @param tipsAndOfferEmails the host agreed to tips and offers by email
 * @param mobileNumber       the host's verified mobile number in international format, {@code null} when none
 * @param tripUpdateTexts    the host wants text messages about bookings and trips on that number
 */
public record HostContact(UUID hostId, String email, String firstName, String lastName, boolean tripUpdateEmails,
                          boolean tipsAndOfferEmails, String mobileNumber, boolean tripUpdateTexts) {
}
