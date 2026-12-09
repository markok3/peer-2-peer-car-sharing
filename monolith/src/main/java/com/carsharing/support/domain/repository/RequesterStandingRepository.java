package com.carsharing.support.domain.repository;

import com.carsharing.support.domain.model.RequesterStanding;
import com.carsharing.support.domain.model.StandingId;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Support's copies of account standings (support v6). No deletes. */
public interface RequesterStandingRepository extends Repository<RequesterStanding, StandingId> {

    RequesterStanding save(RequesterStanding standing);

    Optional<RequesterStanding> findById(StandingId id);
}
