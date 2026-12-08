package com.carsharing.listing.application.service.impl;

import com.carsharing.listing.ListedCarSnapshot;
import com.carsharing.listing.ListedCars;
import com.carsharing.listing.domain.enums.ListingStatus;
import com.carsharing.listing.domain.model.Listing;
import com.carsharing.listing.domain.model.ListingId;
import com.carsharing.listing.domain.repository.ListingRepository;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Answers {@link ListedCars} from the listings. Read-only. Listings that never went live (still in progress or
 * submitted) are not answered: nobody outside the host has seen them.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ListedCarsImpl implements ListedCars {

    private static final Set<ListingStatus> SEEN_BY_RENTERS =
            EnumSet.of(ListingStatus.ACTIVE, ListingStatus.PAUSED, ListingStatus.DELISTED);

    private final ListingRepository listings;

    @Override
    public Optional<ListedCarSnapshot> listedCar(UUID listingId) {
        return listings.findById(new ListingId(listingId))
                .filter(listing -> SEEN_BY_RENTERS.contains(listing.getStatus()))
                .filter(listing -> Objects.nonNull(listing.getDailyPrice()))
                .map(this::toSnapshot);
    }

    @Override
    public Optional<ListedCarSnapshot> carOnRecord(UUID listingId) {
        return listings.findById(new ListingId(listingId)).map(this::toSnapshot);
    }

    private ListedCarSnapshot toSnapshot(Listing listing) {
        boolean priced = Objects.nonNull(listing.getDailyPrice());
        return new ListedCarSnapshot(listing.getId().value(), listing.carName(), listing.thumbnailUrl(),
                Objects.isNull(listing.getLocation()) ? null : listing.getLocation().city(),
                priced ? listing.getDailyPrice().amount() : null, priced ? listing.getDailyPrice().currency() : null,
                listing.getStatus().name(), listing.getHostId().value());
    }
}
