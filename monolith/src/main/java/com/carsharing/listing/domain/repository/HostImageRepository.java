package com.carsharing.listing.domain.repository;

import com.carsharing.listing.domain.model.HostImage;
import com.carsharing.listing.domain.model.ImageId;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/**
 * Spring Data repository of {@link HostImage}, Listing's copy of the hosts' ready images.
 */
public interface HostImageRepository extends Repository<HostImage, ImageId> {

    HostImage save(HostImage image);

    Optional<HostImage> findById(ImageId id);

    List<HostImage> findAllByIdIn(List<ImageId> ids);
}
