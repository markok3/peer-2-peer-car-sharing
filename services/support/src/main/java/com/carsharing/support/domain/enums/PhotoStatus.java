package com.carsharing.support.domain.enums;

/**
 * How a photo in a case's thread shows right now: {@code PROCESSING} until Media's answer arrived, {@code READY}, or
 * {@code REJECTED} (Media refused it, or it is not the author's own image).
 */
public enum PhotoStatus {
    PROCESSING, READY, REJECTED
}
