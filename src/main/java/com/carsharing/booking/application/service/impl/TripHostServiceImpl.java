package com.carsharing.booking.application.service.impl;

import com.carsharing.booking.application.service.ITripHostService;
import com.carsharing.booking.domain.model.HostId;
import com.carsharing.booking.domain.model.TripHost;
import com.carsharing.booking.domain.repository.TripHostRepository;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Keeps Booking's copies of hosts' public profiles (see {@link ITripHostService}). */
@Service
@Transactional
@RequiredArgsConstructor
public class TripHostServiceImpl implements ITripHostService {

    private final TripHostRepository tripHosts;

    @Override
    public void publicProfileChanged(HostId hostId, String firstName, String photoThumbnailUrl, Instant changedAt) {
        TripHost profile = tripHosts.findById(hostId)
                .map(known -> {
                    known.changed(firstName, photoThumbnailUrl, changedAt);
                    return known;
                })
                .orElseGet(() -> TripHost.shared(hostId, firstName, photoThumbnailUrl, changedAt));
        tripHosts.save(profile);
    }
}
