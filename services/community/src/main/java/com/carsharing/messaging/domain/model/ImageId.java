package com.carsharing.messaging.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** Messaging's typed id of an image Media stores (a photo in a message), stored in a single UUID column. */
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
