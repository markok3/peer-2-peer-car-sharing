package com.carsharing.shared.audit.enums;

/** What kind of staff request an audit log entry records. */
public enum StaffActionKind {

    /** A request that may change something (POST, PUT, PATCH, DELETE), whether it succeeded or not. */
    CHANGE,

    /** One record opened: an account, a booking, a listing, a claim or a case (personal data was shown). */
    VIEW,

    /** A search that may find personal data, for example accounts by name or email. */
    SEARCH
}
