package com.carsharing.listing.domain.repository;

import com.carsharing.listing.domain.model.Host;
import com.carsharing.listing.domain.model.HostId;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/**
 * Spring Data repository of the {@link Host} aggregate. Only the operations declared here exist.
 */
public interface HostRepository extends Repository<Host, HostId> {

    Host save(Host host);

    Optional<Host> findById(HostId id);
}
