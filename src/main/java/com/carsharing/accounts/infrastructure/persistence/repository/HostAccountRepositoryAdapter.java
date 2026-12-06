package com.carsharing.accounts.infrastructure.persistence.repository;

import com.carsharing.accounts.domain.model.Email;
import com.carsharing.accounts.domain.model.HostAccount;
import com.carsharing.accounts.domain.model.HostId;
import com.carsharing.accounts.domain.repository.HostAccountRepository;
import com.carsharing.accounts.infrastructure.persistence.entity.HostAccountJpaEntity;
import com.carsharing.accounts.infrastructure.persistence.mapper.HostAccountPersistenceMapper;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class HostAccountRepositoryAdapter implements HostAccountRepository {

    private final HostAccountJpaRepository jpaRepository;
    private final HostAccountPersistenceMapper mapper;

    @Override
    public HostAccount save(HostAccount account) {
        HostAccountJpaEntity entity = jpaRepository.findById(account.getId().value())
                .map(existing -> {
                    mapper.updateEntity(account, existing);
                    return existing;
                })
                .orElseGet(() -> mapper.toEntity(account));
        return mapper.toDomain(jpaRepository.save(entity));
    }

    @Override
    public Optional<HostAccount> findById(HostId id) {
        return jpaRepository.findById(id.value()).map(mapper::toDomain);
    }

    @Override
    public boolean existsByEmail(Email email) {
        return jpaRepository.existsByEmail(email.value());
    }
}
