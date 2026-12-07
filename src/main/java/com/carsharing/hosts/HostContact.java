package com.carsharing.hosts;

import java.util.UUID;

/**
 * Published language of {@link HostContacts}: plain values only, no domain types.
 *
 * @param tripUpdateEmails   the host wants emails about bookings and trips
 * @param tipsAndOfferEmails the host agreed to tips and offers by email
 */
public record HostContact(UUID hostId, String email, String firstName, String lastName, boolean tripUpdateEmails,
                            boolean tipsAndOfferEmails) {
}
