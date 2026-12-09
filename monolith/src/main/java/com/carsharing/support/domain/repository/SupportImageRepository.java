package com.carsharing.support.domain.repository;

import com.carsharing.support.domain.model.SupportImage;
import com.carsharing.support.domain.model.SupportImageId;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Support's copies of Media's answers about images; never deleted. */
public interface SupportImageRepository extends Repository<SupportImage, SupportImageId> {

    SupportImage save(SupportImage image);

    Optional<SupportImage> findById(SupportImageId id);

    List<SupportImage> findByIdIn(Collection<SupportImageId> ids);
}
