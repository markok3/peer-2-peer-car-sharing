package com.carsharing.media.application.dto;

/**
 * How many ready images were queued to get variants of the current specification.
 */
public record ReprocessingResponse(int specVersion, int requested) {
}
