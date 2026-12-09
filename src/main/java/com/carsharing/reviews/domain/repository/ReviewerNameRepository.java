package com.carsharing.reviews.domain.repository;

import com.carsharing.reviews.domain.model.ReviewerName;
import com.carsharing.reviews.domain.model.ReviewerNameId;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Spring Data repository of the local name copies ({@link ReviewerName}). Only the operations declared here exist. */
public interface ReviewerNameRepository extends Repository<ReviewerName, ReviewerNameId> {

    ReviewerName save(ReviewerName name);

    Optional<ReviewerName> findById(ReviewerNameId id);
}
