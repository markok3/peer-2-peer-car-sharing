package com.carsharing.inspections.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;

/**
 * The permanent public URLs of a photo's variants, as Media published them. Shown without asking Media.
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
