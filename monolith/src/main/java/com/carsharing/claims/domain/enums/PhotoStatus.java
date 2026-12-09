package com.carsharing.claims.domain.enums;

/**
 * How a claim's photo shows right now, worked out when the claim is read: Media is still processing it, it is ready, or
 * it can't be shown (rejected, or not the host's own image).
 */
public enum PhotoStatus {
    PROCESSING,
    READY,
    REJECTED
}
