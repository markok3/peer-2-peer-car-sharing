package com.carsharing.shared.api;

import java.time.Instant;
import java.util.Map;

/**
 * Error body returned by every endpoint.
 */
public record ErrorResponse(
        String path,
        int status,
        String error,
        String message,
        Map<String, String> fieldErrors,
        Instant timestamp
) {
}
