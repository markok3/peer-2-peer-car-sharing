package com.carsharing.renters;

import java.util.UUID;

/**
 * Published language of {@link RenterContacts}: plain values only, no domain types.
 *
 * @param tripUpdateEmails   the renter wants emails about bookings and trips
 * @param tipsAndOfferEmails the renter agreed to tips and offers by email
 */
public record RenterContact(UUID renterId, String email, String firstName, String lastName, boolean tripUpdateEmails,
                            boolean tipsAndOfferEmails) {
}
