package com.carsharing.media.domain.repository;

import com.carsharing.media.domain.enums.ImageStatus;
import com.carsharing.media.domain.model.Image;
import com.carsharing.media.domain.model.ImageId;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.repository.Repository;

/**
 * Images are never deleted. Spring Data repository of the {@link Image} aggregate; saving publishes its events.
 */
public interface ImageRepository extends Repository<Image, ImageId> {

    Image save(Image image);

    Optional<Image> findById(ImageId id);

    List<Image> findByIdIn(Collection<ImageId> ids);

    /** Ready images made with an older variant specification (reprocessing), oldest first, one page at a time. */
    List<Image> findByStatusAndSpecVersionLessThanOrderByCreatedAtAsc(ImageStatus status, int specVersion,
                                                                       Pageable page);
}
