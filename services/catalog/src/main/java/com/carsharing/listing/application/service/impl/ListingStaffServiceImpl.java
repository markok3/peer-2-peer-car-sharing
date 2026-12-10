package com.carsharing.listing.application.service.impl;

import com.carsharing.listing.TripsUnderWay;
import com.carsharing.listing.application.dto.RemoveListingRequest;
import com.carsharing.listing.application.dto.RestoreListingRequest;
import com.carsharing.listing.application.dto.StaffListingResponse;
import com.carsharing.listing.application.dto.StaffListingSearchResponse;
import com.carsharing.listing.application.mapper.ListingDtoMapper;
import com.carsharing.listing.application.service.IListingStaffService;
import com.carsharing.listing.domain.enums.ListingStatus;
import com.carsharing.listing.domain.exception.ListingNotFoundException;
import com.carsharing.listing.domain.model.Listing;
import com.carsharing.listing.domain.model.ListingId;
import com.carsharing.listing.domain.repository.ListingRepository;
import com.carsharing.listing.domain.repository.ListingStaffSpecifications;
import java.time.Clock;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Staff use cases on listings (support v6). Thin: load, call the listing, save, map; the rules live in Listing. */
@Service
@Transactional
@RequiredArgsConstructor
public class ListingStaffServiceImpl implements IListingStaffService {

    private static final int MAX_PAGE = 50;

    private final ListingRepository listings;
    private final ListingDtoMapper mapper;
    private final TripsUnderWay tripsUnderWay;
    private final Clock clock;

    @Override
    @Transactional(readOnly = true)
    public StaffListingSearchResponse search(String query, UUID hostId, ListingStatus status, int page, int size) {
        Page<Listing> found = listings.findAll(
                Specification.allOf(ListingStaffSpecifications.matching(query), ListingStaffSpecifications.ofHost(hostId),
                        ListingStaffSpecifications.withStatus(status)),
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE),
                        Sort.by(Sort.Direction.DESC, "createdAt")));
        return new StaffListingSearchResponse(found.map(mapper::toStaffSummary).getContent(), found.getNumber(),
                found.getSize(), found.getTotalElements(), found.getTotalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public StaffListingResponse get(UUID listingId) {
        return mapper.toStaffResponse(load(listingId));
    }

    @Override
    public StaffListingResponse remove(UUID listingId, UUID staffId, RemoveListingRequest request) {
        return change(listingId, listing -> listing.removeByStaff(request.reason(), request.statement(), staffId,
                clock.instant(), tripsUnderWay.carIsOnTrip(listing.getId().value())));
    }

    @Override
    public StaffListingResponse restore(UUID listingId, UUID staffId, RestoreListingRequest request) {
        return change(listingId, listing -> listing.restoreByStaff(staffId, request.note()));
    }

    private StaffListingResponse change(UUID listingId, Consumer<Listing> change) {
        Listing listing = load(listingId);
        change.accept(listing);
        return mapper.toStaffResponse(listings.save(listing));
    }

    private Listing load(UUID listingId) {
        ListingId id = mapper.toListingId(listingId);
        return listings.findById(id).orElseThrow(() -> new ListingNotFoundException(id));
    }
}
