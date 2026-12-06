package com.carsharing.booking.infrastructure.persistence.repository;

import com.carsharing.booking.domain.model.Booking;
import com.carsharing.booking.domain.model.BookingId;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.RenterId;
import com.carsharing.booking.domain.repository.BookingRepository;
import com.carsharing.booking.infrastructure.persistence.entity.BookingJpaEntity;
import com.carsharing.booking.infrastructure.persistence.mapper.BookingPersistenceMapper;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class BookingRepositoryAdapter implements BookingRepository {

    private final BookingJpaRepository jpaRepository;
    private final BookingPersistenceMapper mapper;

    @Override
    public Booking save(Booking booking) {
        BookingJpaEntity entity = jpaRepository.findById(booking.getId().value())
                .map(existing -> {
                    mapper.updateEntity(booking, existing);
                    return existing;
                })
                .orElseGet(() -> mapper.toEntity(booking));
        return mapper.toDomain(jpaRepository.save(entity));
    }

    @Override
    public Optional<Booking> findById(BookingId id) {
        return jpaRepository.findById(id.value()).map(mapper::toDomain);
    }

    @Override
    public List<Booking> findByRenterId(RenterId renterId) {
        return jpaRepository.findByRenterIdOrderByStartDateDesc(renterId.value()).stream()
                .map(mapper::toDomain).toList();
    }

    @Override
    public List<Booking> findByHostId(HostId hostId) {
        return jpaRepository.findByHostIdOrderByStartDateDesc(hostId.value()).stream()
                .map(mapper::toDomain).toList();
    }
}
