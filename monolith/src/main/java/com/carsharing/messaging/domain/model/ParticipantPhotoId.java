package com.carsharing.messaging.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Embeddable;
import java.io.Serializable;
import java.util.UUID;

/** Messaging's typed id of a {@link ParticipantPhoto}: the participant's account id. */
@Embeddable
public record ParticipantPhotoId(UUID value) implements Serializable {

    public ParticipantPhotoId {
        Guard.notNull(value, "ParticipantPhotoId");
    }

    @Override
    public String toString() {
        return value.toString();
    }
}
