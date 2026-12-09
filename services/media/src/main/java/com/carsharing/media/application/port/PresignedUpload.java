package com.carsharing.media.application.port;

import java.net.URI;
import java.time.Instant;
import java.util.Map;

/**
 * Where and how the client sends one file straight to object storage: an HTTP {@code method} on {@code url} with
 * exactly these {@code headers} (they are part of the signature), before {@code expiresAt}.
 */
public record PresignedUpload(URI url, String method, Map<String, String> headers, Instant expiresAt) {
}
