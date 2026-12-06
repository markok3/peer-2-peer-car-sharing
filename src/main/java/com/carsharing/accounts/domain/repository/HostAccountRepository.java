package com.carsharing.accounts.domain.repository;

import com.carsharing.accounts.domain.model.Email;
import com.carsharing.accounts.domain.model.HostAccount;
import com.carsharing.accounts.domain.model.HostId;
import java.util.Optional;

/**
 * Host accounts are never deleted; they are deactivated.
 */
public interface HostAccountRepository {

    HostAccount save(HostAccount account);

    Optional<HostAccount> findById(HostId id);

    boolean existsByEmail(Email email);
}
