/**
 * Media: images uploaded by renters, hosts and staff, stored in Amazon S3 with resized variants.
 * <p>
 * A generic subdomain, like Notifications: it knows nothing about cars, listings, renters or hosts. Other modules
 * keep an image's id (a car's photos, an avatar, a driver's license photo) and, for public images, the permanent
 * URLs of its variants from the {@code ImageProcessed} event. Nothing in Media depends on another business module, so it can become its own
 * service unchanged: its REST API and its events are its whole contract.
 * <p>
 * Flow: the client asks for upload tickets (one per file, several files at once), uploads each file straight to
 * S3 with its presigned URL, then completes the upload. Processing runs asynchronously (event listener): it checks
 * the file really is an image, strips its metadata (EXIF, GPS), writes a WebP master and the variants
 * (thumbnail, small, medium, large) under deterministic keys, and publishes {@code ImageProcessed} or
 * {@code ImageRejected}.
 * <p>
 * Public images (car photos, avatars) have permanent URLs: public base URL (CloudFront in production) + key under
 * {@code public/}. Private images (documents) are only reachable through short-lived presigned URLs, after
 * {@code Image.isViewableBy}.
 * <p>
 * Storage and image processing sit behind the ports {@code IObjectStorage} and {@code IImageProcessor}
 * (S3 with the AWS SDK v2; Thumbnailator, TwelveMonkeys and libwebp).
 */
@ApplicationModule(displayName = "Media", allowedDependencies = {"shared"})
package com.carsharing.media;

import org.springframework.modulith.ApplicationModule;
