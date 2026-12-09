package com.carsharing.messaging.domain.enums;

/** Who wrote a message: one of the participants, or the platform (a system notice). */
public enum SenderRole {
    RENTER,
    HOST,
    SYSTEM;

    public static SenderRole of(ParticipantRole role) {
        return role == ParticipantRole.RENTER ? RENTER : HOST;
    }

    /** The side of the conversation a participant's message came from; a system notice has none. */
    public ParticipantRole participant() {
        return switch (this) {
            case RENTER -> ParticipantRole.RENTER;
            case HOST -> ParticipantRole.HOST;
            case SYSTEM -> throw new IllegalStateException("A system notice has no participant");
        };
    }
}
