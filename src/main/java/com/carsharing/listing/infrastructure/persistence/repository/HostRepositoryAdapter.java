package com.carsharing.listing.infrastructure.persistence.repository;

import com.carsharing.listing.domain.model.Host;
import com.carsharing.listing.domain.model.HostId;
import com.carsharing.listing.domain.repository.HostRepository;
import com.carsharing.listing.infrastructure.persistence.entity.HostJpaEntity;
import com.carsharing.listing.infrastructure.persistence.mapper.HostPersistenceMapper;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class HostRepositoryAdapter implements HostRepository {

    private final HostJpaRepository jpaRepository;
    private final HostPersistenceMapper mapper;

    @Override
    public Host save(Host host) {
        HostJpaEntity entity = jpaRepository.findById(host.getId().value())
                .map(existing -> {
                    mapper.updateEntity(host, existing);
                    return existing;
                })
                .orElseGet(() -> mapper.toEntity(host));
        return mapper.toDomain(jpaRepository.save(entity));
    }

    @Override
    public Optional<Host> findById(HostId id) {
        return jpaRepository.findById(id.value()).map(mapper::toDomain);
    }
}
