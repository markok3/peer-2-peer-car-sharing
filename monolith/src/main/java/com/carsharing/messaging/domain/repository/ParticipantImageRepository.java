package com.carsharing.messaging.domain.repository;

import com.carsharing.messaging.domain.model.ImageId;
import com.carsharing.messaging.domain.model.ParticipantImage;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

public interface ParticipantImageRepository extends Repository<ParticipantImage, ImageId> {

    ParticipantImage save(ParticipantImage image);

    Optional<ParticipantImage> findById(ImageId id);

    /** The images of a message being sent that Messaging already knows. */
    List<ParticipantImage> findAllById(Iterable<ImageId> ids);
}
