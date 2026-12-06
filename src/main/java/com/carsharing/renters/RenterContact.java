package com.carsharing.renters;

import java.util.UUID;

/**
 * Published language of {@link RenterContacts}: plain values only, no domain types.
 */
public record RenterContact(UUID renterId, String email, String firstName, String lastName) {
}
