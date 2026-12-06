package com.carsharing.accounts.infrastructure.persistence.repository;

import com.carsharing.accounts.infrastructure.persistence.entity.RenterAccountJpaEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RenterAccountJpaRepository extends JpaRepository<RenterAccountJpaEntity, UUID> {

    boolean existsByEmail(String email);
}
