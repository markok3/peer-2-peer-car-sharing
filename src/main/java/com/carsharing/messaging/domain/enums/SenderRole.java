package com.carsharing.messaging.domain.enums;

/** Who wrote a message: one of the participants, or the platform (a system notice). */
public enum SenderRole {
    RENTER,
    HOST,
    SYSTEM;

    public static SenderRole of(ParticipantRole role) {
        return role == ParticipantRole.RENTER ? RENTER : HOST;
    }
}
