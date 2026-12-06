package com.carsharing.media.application.port;

import java.net.URI;
import java.util.OptionalLong;

/**
 * Object storage as Media needs it. Implemented for Amazon S3 (and S3-compatible stores such as S3Mock locally)
 * by {@code infrastructure.storage.S3ObjectStorage}; the rest of the module never sees the AWS SDK.
 */
public interface IObjectStorage {

    /**
     * A short-lived URL the client uses to upload one file directly to storage. Type and size are signed, so storage
     * refuses a different file.
     */
    PresignedUpload presignUpload(String key, String contentType, long sizeBytes);

    /** Size of the stored object, empty when there is none. */
    OptionalLong sizeOf(String key);

    byte[] read(String key);

    /**
     * Stores {@code content} with the given caching policy.
     */
    void write(String key, byte[] content, String contentType, CachePolicy cachePolicy);

    /**
     * A short-lived presigned URL to read a private object. Call only after checking that the caller may see it.
     */
    URI presignedDownloadUrl(String key);

    /** How browsers and the CDN may cache a stored object. */
    enum CachePolicy {
        /** Never changes under its key, anyone may cache it (public variants). */
        PUBLIC_IMMUTABLE,
        /** Never changes under its key, only the viewer's browser may cache it (private variants). */
        PRIVATE_IMMUTABLE,
        /** Revalidate on every read (the master). */
        NO_CACHE
    }
}
