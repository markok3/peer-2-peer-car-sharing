package com.carsharing.claims.domain.enums;

/** What an entry of a claim's timeline records. */
public enum EntryKind {
    FILED,
    ACCEPTED,
    DISPUTED,
    /** The renter's answer window passed without an answer: the claim went to our team. */
    NO_ANSWER,
    COMMENT,
    /** A staff note, never shown to the host or the renter. */
    NOTE,
    DECIDED,
    WITHDRAWN
}
