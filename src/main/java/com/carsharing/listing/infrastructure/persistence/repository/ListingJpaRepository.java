package com.carsharing.listing.infrastructure.persistence.repository;

import com.carsharing.listing.infrastructure.persistence.entity.ListingJpaEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface ListingJpaRepository extends JpaRepository<ListingJpaEntity, UUID>,
        JpaSpecificationExecutor<ListingJpaEntity> {

    List<ListingJpaEntity> findByHostIdOrderByCreatedAtDesc(UUID hostId);
}
