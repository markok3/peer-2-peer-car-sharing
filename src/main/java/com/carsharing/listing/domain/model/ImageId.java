package com.carsharing.listing.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/**
 * Listing's reference to an image of the Media module, by id only.
 */
@Embeddable
public record ImageId(UUID value) implements Serializable {

    public ImageId {
        Guard.notNull(value, "ImageId");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
