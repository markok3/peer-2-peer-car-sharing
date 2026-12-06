package com.carsharing.booking.infrastructure.persistence.repository;

import com.carsharing.booking.infrastructure.persistence.entity.CarCalendarJpaEntity;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CarCalendarJpaRepository extends JpaRepository<CarCalendarJpaEntity, UUID> {
}
