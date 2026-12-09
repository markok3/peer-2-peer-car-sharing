package com.carsharing.messaging.domain.enums;

/** Which side of a conversation an account is on. Staff are never participants. */
public enum ParticipantRole {
    RENTER,
    HOST;

    public ParticipantRole counterpart() {
        return this == RENTER ? HOST : RENTER;
    }
}
