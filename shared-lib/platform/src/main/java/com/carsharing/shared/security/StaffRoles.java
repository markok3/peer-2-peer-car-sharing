package com.carsharing.shared.security;

/**
 * Staff realm roles beyond {@code STAFF} (support v6). Every staff member is an agent; a supervisor may also terminate
 * accounts, give goodwill refunds above the agent limit and read the staff audit log.
 */
public final class StaffRoles {

    /** Realm role in Keycloak's {@code staff} realm, also the name used in {@code hasRole(...)}. */
    public static final String SUPERVISOR = "SUPERVISOR";

    private StaffRoles() {
    }
}
