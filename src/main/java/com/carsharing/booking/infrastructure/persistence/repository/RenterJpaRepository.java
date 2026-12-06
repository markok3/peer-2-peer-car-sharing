package com.carsharing.booking.infrastructure.persistence.repository;

import com.carsharing.booking.infrastructure.persistence.entity.RenterJpaEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RenterJpaRepository extends JpaRepository<RenterJpaEntity, UUID> {
}
