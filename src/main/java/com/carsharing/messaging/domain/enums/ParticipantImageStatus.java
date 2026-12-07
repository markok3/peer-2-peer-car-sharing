package com.carsharing.messaging.domain.enums;

/** What Media answered about a participant's image. */
public enum ParticipantImageStatus {
    /** Processed: it has its permanent URLs. */
    READY,
    /** Media could not use the file (not a picture, too large...). Permanent. */
    REJECTED
}
