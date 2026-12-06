package com.carsharing.listing.infrastructure.persistence.repository;

import com.carsharing.listing.domain.model.HostId;
import com.carsharing.listing.domain.model.Listing;
import com.carsharing.listing.domain.model.ListingId;
import com.carsharing.listing.domain.repository.ListingRepository;
import com.carsharing.listing.domain.repository.ListingSearchCriteria;
import com.carsharing.listing.infrastructure.persistence.entity.ListingJpaEntity;
import com.carsharing.listing.infrastructure.persistence.mapper.ListingPersistenceMapper;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ListingRepositoryAdapter implements ListingRepository {

    private final ListingJpaRepository jpaRepository;
    private final ListingPersistenceMapper mapper;

    @Override
    public Listing save(Listing listing) {
        ListingJpaEntity entity = jpaRepository.findById(listing.getId().value())
                .map(existing -> {
                    mapper.updateEntity(listing, existing);
                    return existing;
                })
                .orElseGet(() -> mapper.toEntity(listing));
        return mapper.toDomain(jpaRepository.save(entity));
    }

    @Override
    public Optional<Listing> findById(ListingId id) {
        return jpaRepository.findById(id.value()).map(mapper::toDomain);
    }

    @Override
    public List<Listing> findByHostId(HostId hostId) {
        return jpaRepository.findByHostIdOrderByCreatedAtDesc(hostId.value()).stream().map(mapper::toDomain).toList();
    }

    @Override
    public List<Listing> searchActive(ListingSearchCriteria criteria) {
        return jpaRepository.findAll(ListingSpecifications.matching(criteria)).stream().map(mapper::toDomain).toList();
    }
}
