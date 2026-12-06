package com.carsharing.accounts.domain.repository;

import com.carsharing.accounts.domain.model.Email;
import com.carsharing.accounts.domain.model.RenterAccount;
import com.carsharing.accounts.domain.model.RenterId;
import java.util.Optional;

/**
 * Renter accounts are never deleted; they are deactivated.
 */
public interface RenterAccountRepository {

    RenterAccount save(RenterAccount account);

    Optional<RenterAccount> findById(RenterId id);

    boolean existsByEmail(Email email);
}
