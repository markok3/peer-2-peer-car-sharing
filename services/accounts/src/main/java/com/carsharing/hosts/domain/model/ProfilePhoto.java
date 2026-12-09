package com.carsharing.hosts.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.Embedded;

/**
 * The host's profile photo: a public Media image with its permanent URLs, kept in the host account so it is shown
 * without calling Media.
 *
 * @param specVersion the Media processing version the URLs belong to
 */
@Embeddable
public record ProfilePhoto(
        @Embedded @AttributeOverride(name = "value", column = @Column(name = "profile_photo_id")) ImageId imageId,
        @Column(name = "profile_photo_spec_version") int specVersion,
        @Embedded
        @AttributeOverride(name = "thumbnailUrl", column = @Column(name = "profile_photo_thumbnail_url"))
        @AttributeOverride(name = "smallUrl", column = @Column(name = "profile_photo_small_url"))
        @AttributeOverride(name = "mediumUrl", column = @Column(name = "profile_photo_medium_url"))
        @AttributeOverride(name = "largeUrl", column = @Column(name = "profile_photo_large_url"))
        ImageUrls urls
) {

    public ProfilePhoto {
        Guard.notNull(imageId, "imageId");
        Guard.notNull(urls, "urls");
    }

    public static ProfilePhoto of(UploadedImage image) {
        return new ProfilePhoto(image.getId(), image.getSpecVersion(), image.getUrls());
    }

    public boolean shows(ImageId image) {
        return imageId.equals(image);
    }
}
