package com.carsharing.hosts.domain.repository;

import com.carsharing.hosts.domain.model.HostAccount;
import com.carsharing.hosts.domain.model.HostId;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

/**
 * Host accounts are never deleted; they are suspended or closed.
 * <p>
 * A Spring Data repository of the aggregate itself. It extends the bare {@link Repository} marker, so it offers
 * only the operations declared here (no delete). Saving publishes the aggregate's domain events.
 */
public interface HostAccountRepository extends Repository<HostAccount, HostId>,
        JpaSpecificationExecutor<HostAccount> {

    HostAccount save(HostAccount account);

    Optional<HostAccount> findById(HostId id);

    /** Accounts opened before {@code HostPublicProfileChanged} existed and not shared since. */
    List<HostAccount> findByPublicProfileSharedAtIsNull();
}
