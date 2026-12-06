package com.carsharing.listing.domain.repository;

import com.carsharing.listing.domain.model.Host;
import com.carsharing.listing.domain.model.HostId;
import java.util.Optional;

public interface HostRepository {

    Host save(Host host);

    Optional<Host> findById(HostId id);
}
