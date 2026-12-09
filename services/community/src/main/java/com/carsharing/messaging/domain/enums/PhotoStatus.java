package com.carsharing.messaging.domain.enums;

/** How a photo of a message shows right now, worked out from Messaging's copy of the image whenever it is read. */
public enum PhotoStatus {
    /** Media's answer has not reached Messaging yet. */
    PROCESSING,
    /** Processed: it has its permanent URLs. */
    READY,
    /** Media could not use the file, or it is not the sender's own image: never shown. */
    REJECTED
}
