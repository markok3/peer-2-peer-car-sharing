package com.carsharing.hosts.domain.repository;

import com.carsharing.hosts.domain.model.UploadedImage;
import com.carsharing.hosts.domain.model.ImageId;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/**
 * Spring Data repository of {@link UploadedImage}, Hosts' copy of the hosts' ready images.
 */
public interface UploadedImageRepository extends Repository<UploadedImage, ImageId> {

    UploadedImage save(UploadedImage image);

    Optional<UploadedImage> findById(ImageId id);
}
