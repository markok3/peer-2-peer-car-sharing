package com.carsharing.accounts.infrastructure.persistence.repository;

import com.carsharing.accounts.infrastructure.persistence.entity.HostAccountJpaEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface HostAccountJpaRepository extends JpaRepository<HostAccountJpaEntity, UUID> {

    boolean existsByEmail(String email);
}
