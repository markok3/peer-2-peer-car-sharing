package com.carsharing.renters.domain.repository;

import com.carsharing.renters.domain.model.RenterAccount;
import com.carsharing.renters.domain.model.RenterId;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.repository.Repository;

/**
 * Renter accounts are never deleted; they are suspended or closed.
 * <p>
 * A Spring Data repository of the aggregate itself. It extends the bare {@link Repository} marker, so it offers
 * only the operations declared here (no delete) and staff searches ({@link RenterAccountSpecifications}). Saving
 * publishes the aggregate's domain events.
 */
public interface RenterAccountRepository extends Repository<RenterAccount, RenterId>,
        JpaSpecificationExecutor<RenterAccount> {

    RenterAccount save(RenterAccount account);

    Optional<RenterAccount> findById(RenterId id);
}
