package com.carsharing.balances.domain.repository;

import com.carsharing.balances.domain.model.HostId;
import com.carsharing.balances.domain.model.PayoutHost;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Spring Data repository of Balances' local copies of hosts. Never deleted. */
public interface PayoutHostRepository extends Repository<PayoutHost, HostId> {

    PayoutHost save(PayoutHost host);

    Optional<PayoutHost> findById(HostId id);
}
