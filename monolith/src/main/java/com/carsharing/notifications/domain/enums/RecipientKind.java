package com.carsharing.notifications.domain.enums;

/**
 * Which kind of account a message goes to. Renter and host accounts are separate logins with separate ids, so the
 * kind says where to look the account up.
 */
public enum RecipientKind {
    RENTER,
    HOST
}
