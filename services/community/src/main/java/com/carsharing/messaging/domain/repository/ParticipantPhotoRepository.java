package com.carsharing.messaging.domain.repository;

import com.carsharing.messaging.domain.enums.ParticipantRole;
import com.carsharing.messaging.domain.model.ParticipantPhoto;
import com.carsharing.messaging.domain.model.ParticipantPhotoId;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.repository.Repository;

/**
 * Spring Data repository of Messaging's copies of participants' profile photos. Only the operations declared here
 * exist.
 */
public interface ParticipantPhotoRepository extends Repository<ParticipantPhoto, ParticipantPhotoId> {

    ParticipantPhoto save(ParticipantPhoto photo);

    Optional<ParticipantPhoto> findById(ParticipantPhotoId id);

    /** The thumbnail URL of this participant's photo, {@code null} when Messaging knows none. */
    default String thumbnailOf(ParticipantRole role, UUID accountId) {
        return findById(new ParticipantPhotoId(accountId))
                .filter(photo -> photo.belongsTo(role))
                .map(ParticipantPhoto::getThumbnailUrl)
                .orElse(null);
    }
}
