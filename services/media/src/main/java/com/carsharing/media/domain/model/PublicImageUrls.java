package com.carsharing.media.domain.model;

import java.net.URI;

/**
 * The permanent address of a public variant: the public base URL (the CDN in production, S3Mock locally) followed
 * by the variant's key. Configuration, so it is implemented outside the domain
 * ({@code infrastructure.storage.ConfiguredPublicImageUrls}); the aggregate uses it to put the URLs in
 * {@code ImageProcessed}.
 */
public interface PublicImageUrls {

    URI urlOf(String publicKey);
}
