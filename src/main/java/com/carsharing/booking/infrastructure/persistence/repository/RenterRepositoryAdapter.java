package com.carsharing.booking.infrastructure.persistence.repository;

import com.carsharing.booking.domain.model.Renter;
import com.carsharing.booking.domain.model.RenterId;
import com.carsharing.booking.domain.repository.RenterRepository;
import com.carsharing.booking.infrastructure.persistence.entity.RenterJpaEntity;
import com.carsharing.booking.infrastructure.persistence.mapper.RenterPersistenceMapper;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class RenterRepositoryAdapter implements RenterRepository {

    private final RenterJpaRepository jpaRepository;
    private final RenterPersistenceMapper mapper;

    @Override
    public Renter save(Renter renter) {
        RenterJpaEntity entity = jpaRepository.findById(renter.getId().value())
                .map(existing -> {
                    mapper.updateEntity(renter, existing);
                    return existing;
                })
                .orElseGet(() -> mapper.toEntity(renter));
        return mapper.toDomain(jpaRepository.save(entity));
    }

    @Override
    public Optional<Renter> findById(RenterId id) {
        return jpaRepository.findById(id.value()).map(mapper::toDomain);
    }
}
