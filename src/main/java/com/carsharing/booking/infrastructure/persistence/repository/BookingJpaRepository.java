package com.carsharing.booking.infrastructure.persistence.repository;

import com.carsharing.booking.infrastructure.persistence.entity.BookingJpaEntity;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookingJpaRepository extends JpaRepository<BookingJpaEntity, UUID> {

    List<BookingJpaEntity> findByRenterIdOrderByStartDateDesc(UUID renterId);

    List<BookingJpaEntity> findByHostIdOrderByStartDateDesc(UUID hostId);
}
