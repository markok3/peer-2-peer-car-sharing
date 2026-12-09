package com.carsharing.media.domain.enums;

/**
 * Lifecycle of an image: AWAITING_UPLOAD → UPLOADED → READY or REJECTED.
 */
public enum ImageStatus {

    /** A ticket was handed out; the file is not in storage yet (or the upload was not completed). */
    AWAITING_UPLOAD,

    /** The original file is in storage and waits to be checked and processed. */
    UPLOADED,

    /** Checked, cleaned and resized: the variants can be shown. */
    READY,

    /** Not an acceptable image; it never becomes ready. */
    REJECTED
}
