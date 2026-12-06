package com.carsharing.accounts.domain.repository;

import com.carsharing.accounts.domain.model.Email;
import com.carsharing.accounts.domain.model.RenterAccount;
import com.carsharing.accounts.domain.model.RenterId;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/**
 * Renter accounts are never deleted; they are deactivated.
 * <p>
 * A Spring Data repository of the aggregate itself. It extends the bare {@link Repository} marker, so it offers
 * only the operations declared here (no delete). Saving publishes the aggregate's domain events.
 */
@org.jmolecules.ddd.annotation.Repository
public interface RenterAccountRepository extends Repository<RenterAccount, RenterId> {

    RenterAccount save(RenterAccount account);

    Optional<RenterAccount> findById(RenterId id);

    boolean existsByEmail(Email email);
}
