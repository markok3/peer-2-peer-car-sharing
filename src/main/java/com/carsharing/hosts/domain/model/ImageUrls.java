package com.carsharing.hosts.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;

/**
 * The permanent public URLs of an image's variants, as Media published them (CDN in production). Hosts' own value
 * object; Listing has its own.
 */
@Embeddable
public record ImageUrls(String thumbnailUrl, String smallUrl, String mediumUrl, String largeUrl) {

    public ImageUrls {
        thumbnailUrl = Guard.notBlank(thumbnailUrl, "thumbnailUrl");
        smallUrl = Guard.notBlank(smallUrl, "smallUrl");
        mediumUrl = Guard.notBlank(mediumUrl, "mediumUrl");
        largeUrl = Guard.notBlank(largeUrl, "largeUrl");
    }
}
