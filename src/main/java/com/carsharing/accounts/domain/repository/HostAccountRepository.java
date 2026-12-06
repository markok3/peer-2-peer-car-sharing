package com.carsharing.accounts.domain.repository;

import com.carsharing.accounts.domain.model.Email;
import com.carsharing.accounts.domain.model.HostAccount;
import com.carsharing.accounts.domain.model.HostId;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/**
 * Host accounts are never deleted; they are deactivated.
 * <p>
 * A Spring Data repository of the aggregate itself. It extends the bare {@link Repository} marker, so it offers
 * only the operations declared here (no delete). Saving publishes the aggregate's domain events.
 */
@org.jmolecules.ddd.annotation.Repository
public interface HostAccountRepository extends Repository<HostAccount, HostId> {

    HostAccount save(HostAccount account);

    Optional<HostAccount> findById(HostId id);

    boolean existsByEmail(Email email);
}
