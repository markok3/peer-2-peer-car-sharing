package com.carsharing.inspections.domain.repository;

import com.carsharing.inspections.domain.model.ImageId;
import com.carsharing.inspections.domain.model.RenterImage;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Spring Data repository of the local copies of renters' processed images. Never deleted. */
public interface RenterImageRepository extends Repository<RenterImage, ImageId> {

    RenterImage save(RenterImage image);

    Optional<RenterImage> findById(ImageId id);

    List<RenterImage> findAllById(Iterable<ImageId> ids);
}
