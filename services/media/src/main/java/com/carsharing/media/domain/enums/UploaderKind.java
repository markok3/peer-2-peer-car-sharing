package com.carsharing.media.domain.enums;

/**
 * The kind of account that uploaded an image (each kind is its own login, so ids are only unique per kind).
 */
public enum UploaderKind {
    RENTER,
    HOST,
    STAFF
}
