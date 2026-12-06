package com.carsharing.accounts.infrastructure.persistence.repository;

import com.carsharing.accounts.domain.model.Email;
import com.carsharing.accounts.domain.model.RenterAccount;
import com.carsharing.accounts.domain.model.RenterId;
import com.carsharing.accounts.domain.repository.RenterAccountRepository;
import com.carsharing.accounts.infrastructure.persistence.entity.RenterAccountJpaEntity;
import com.carsharing.accounts.infrastructure.persistence.mapper.RenterAccountPersistenceMapper;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class RenterAccountRepositoryAdapter implements RenterAccountRepository {

    private final RenterAccountJpaRepository jpaRepository;
    private final RenterAccountPersistenceMapper mapper;

    @Override
    public RenterAccount save(RenterAccount account) {
        RenterAccountJpaEntity entity = jpaRepository.findById(account.getId().value())
                .map(existing -> {
                    mapper.updateEntity(account, existing);
                    return existing;
                })
                .orElseGet(() -> mapper.toEntity(account));
        return mapper.toDomain(jpaRepository.save(entity));
    }

    @Override
    public Optional<RenterAccount> findById(RenterId id) {
        return jpaRepository.findById(id.value()).map(mapper::toDomain);
    }

    @Override
    public boolean existsByEmail(Email email) {
        return jpaRepository.existsByEmail(email.value());
    }
}
