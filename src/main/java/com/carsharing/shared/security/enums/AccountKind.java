package com.carsharing.shared.security.enums;

import com.carsharing.shared.security.StaffRoles;
import java.util.Arrays;
import java.util.Optional;
import java.util.Set;

/**
 * The kind of login behind a request. Each kind is a separate Keycloak realm, so a renter login and a host login
 * are separate user bases: the same person who rents and hosts has two unrelated accounts.
 * <p>
 * Each realm gives all its users one realm role (its default role), which arrives in the access token under
 * {@code realm_access.roles}. A request gets the role only when the token carries it <em>and</em> it was issued by
 * the matching realm.
 */
public enum AccountKind {

    /** Rents cars. Realm {@code renters}, role {@code RENTER}. */
    RENTER("renters", "RENTER"),

    /** Lists cars as a contractor of the platform. Realm {@code hosts}, role {@code HOST}. */
    HOST("hosts", "HOST"),

    /**
     * Back-office staff (support agents). Realm {@code staff}, role {@code STAFF}; supervisors also carry the realm
     * role {@code SUPERVISOR} (support v6).
     */
    STAFF("staff", "STAFF", Set.of(StaffRoles.SUPERVISOR));

    private final String realm;
    private final String role;
    private final Set<String> extraRoles;

    AccountKind(String realm, String role) {
        this(realm, role, Set.of());
    }

    AccountKind(String realm, String role, Set<String> extraRoles) {
        this.realm = realm;
        this.role = role;
        this.extraRoles = extraRoles;
    }

    public String realm() {
        return realm;
    }

    /** Realm role name in Keycloak, also the name used in {@code hasRole(...)}. */
    public String role() {
        return role;
    }

    /**
     * Further realm roles this kind's tokens may carry next to {@link #role()}, for example {@code SUPERVISOR} for
     * staff. Granted only together with the kind's own role, and only on tokens of this kind's realm.
     */
    public Set<String> extraRoles() {
        return extraRoles;
    }

    /** Spring Security authority, for example {@code ROLE_RENTER}. */
    public String authority() {
        return "ROLE_" + role;
    }

    public static Optional<AccountKind> fromAuthority(String authority) {
        return Arrays.stream(values()).filter(kind -> kind.authority().equals(authority)).findFirst();
    }
}
