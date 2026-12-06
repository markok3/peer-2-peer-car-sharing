package com.carsharing.listing.infrastructure.persistence.repository;

import com.carsharing.listing.infrastructure.persistence.entity.HostJpaEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HostJpaRepository extends JpaRepository<HostJpaEntity, UUID> {
}
