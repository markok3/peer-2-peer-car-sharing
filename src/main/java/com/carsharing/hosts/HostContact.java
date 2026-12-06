package com.carsharing.hosts;

import java.util.UUID;

/**
 * Published language of {@link HostContacts}: plain values only, no domain types.
 */
public record HostContact(UUID hostId, String email, String firstName, String lastName) {
}
