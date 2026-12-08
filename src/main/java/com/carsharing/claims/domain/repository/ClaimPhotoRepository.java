package com.carsharing.claims.domain.repository;

import com.carsharing.claims.domain.model.ClaimPhoto;
import com.carsharing.claims.domain.model.ImageId;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/**
 * Damage claims' copies of hosts' images (Media's answers). Never deleted.
 */
public interface ClaimPhotoRepository extends Repository<ClaimPhoto, ImageId> {

    ClaimPhoto save(ClaimPhoto image);

    Optional<ClaimPhoto> findById(ImageId id);

    List<ClaimPhoto> findByIdIn(Collection<ImageId> ids);
}
