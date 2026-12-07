package com.carsharing.listing.domain.repository;

import com.carsharing.listing.domain.model.HostId;
import com.carsharing.listing.domain.model.HostProfile;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/**
 * Spring Data repository of Listing's copies of hosts' public profiles. Only the operations declared here exist.
 */
public interface HostProfileRepository extends Repository<HostProfile, HostId> {

    HostProfile save(HostProfile profile);

    Optional<HostProfile> findById(HostId id);
}
