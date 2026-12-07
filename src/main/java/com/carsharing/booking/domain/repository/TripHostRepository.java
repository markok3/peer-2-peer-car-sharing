package com.carsharing.booking.domain.repository;

import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.TripHost;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/**
 * Spring Data repository of Booking's copies of hosts' public profiles. Only the operations declared here exist.
 */
public interface TripHostRepository extends Repository<TripHost, HostId> {

    TripHost save(TripHost profile);

    Optional<TripHost> findById(HostId id);

    List<TripHost> findAllByIdIn(Collection<HostId> ids);
}
