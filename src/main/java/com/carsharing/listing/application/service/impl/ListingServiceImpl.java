package com.carsharing.listing.application.service.impl;

import com.carsharing.listing.ListingAvailability;
import com.carsharing.listing.application.dto.ChangePriceRequest;
import com.carsharing.listing.application.dto.CreateListingRequest;
import com.carsharing.listing.application.dto.ListingResponse;
import com.carsharing.listing.application.dto.ListingSearchRequest;
import com.carsharing.listing.application.dto.ListingSearchResultResponse;
import com.carsharing.listing.application.dto.ReviseListingRequest;
import com.carsharing.listing.application.mapper.ListingDtoMapper;
import com.carsharing.listing.application.service.IListingService;
import com.carsharing.listing.application.service.ListingDetails;
import com.carsharing.listing.application.service.ListingMatch;
import com.carsharing.listing.application.service.ListingSearch;
import com.carsharing.listing.domain.exception.ListingNotFoundException;
import com.carsharing.listing.domain.exception.NotAHostException;
import com.carsharing.listing.domain.model.Host;
import com.carsharing.listing.domain.model.HostId;
import com.carsharing.listing.domain.model.Listing;
import com.carsharing.listing.domain.model.ListingId;
import com.carsharing.listing.domain.repository.HostRepository;
import com.carsharing.listing.domain.repository.ListingRepository;
import com.carsharing.listing.domain.repository.ListingSearchCriteria;
import com.carsharing.shared.domain.Guard;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases of the Listing module. Takes request records, returns response records; mapping to and from the
 * domain happens here (MapStruct), so controllers never see aggregates. Orchestrates; the rules live in {@link Listing}.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class ListingServiceImpl implements IListingService {

    private static final double KM_PER_DEGREE_LATITUDE = 111.32;
    private static final double MAX_RADIUS_KM = 200;

    private final ListingRepository listings;
    private final HostRepository hosts;
    private final ObjectProvider<ListingAvailability> availability;
    private final ListingDtoMapper mapper;

    @Override
    public ListingResponse createDraft(UUID actor, CreateListingRequest request) {
        HostId hostId = mapper.toHostId(actor);
        Host host = loadHost(hostId);
        ListingDetails details = mapper.toDetails(request);
        Listing listing = Listing.draft(host, details.car(), details.features(), details.rentalTerms(),
                details.location(), mapper.toMoney(request.dailyPrice()), details.photoUrls());
        return mapper.toResponse(listings.save(listing));
    }

    @Override
    public ListingResponse reviseDetails(UUID actor, UUID listingId, ReviseListingRequest request) {
        ListingDetails details = mapper.toDetails(request);
        return changeOwn(actor, listingId, listing -> {
            listing.updateCarDetails(details.car());
            listing.updateFeatures(details.features());
            listing.updateRentalTerms(details.rentalTerms());
            listing.relocate(details.location());
            listing.replacePhotos(details.photoUrls());
        });
    }

    @Override
    public ListingResponse changeDailyPrice(UUID actor, UUID listingId, ChangePriceRequest request) {
        return changeOwn(actor, listingId, listing -> listing.changeDailyPrice(mapper.toMoney(request.dailyPrice())));
    }

    @Override
    public ListingResponse publish(UUID actor, UUID listingId) {
        Host host = loadHost(mapper.toHostId(actor));
        return changeOwn(actor, listingId, listing -> listing.publish(host));
    }

    @Override
    public ListingResponse delist(UUID actor, UUID listingId) {
        return changeOwn(actor, listingId, Listing::delist);
    }

    @Transactional(readOnly = true)
    @Override
    public ListingResponse getListing(UUID listingId) {
        return mapper.toResponse(load(mapper.toListingId(listingId)));
    }

    @Transactional(readOnly = true)
    @Override
    public List<ListingResponse> listingsOf(UUID hostId) {
        return mapper.toResponses(listings.findByHostId(mapper.toHostId(hostId)));
    }

    @Transactional(readOnly = true)
    @Override
    public List<ListingSearchResultResponse> search(ListingSearchRequest request) {
        return mapper.toSearchResponses(search(mapper.toSearch(request)));
    }

    /**
     * Active listings within the radius, optionally free for the whole period, nearest first.
     */
    private List<ListingMatch> search(ListingSearch search) {
        Guard.isTrue(search.radiusKm() > 0 && search.radiusKm() <= MAX_RADIUS_KM,
                "radiusKm must be above 0 and at most " + (int) MAX_RADIUS_KM);
        double latDelta = search.radiusKm() / KM_PER_DEGREE_LATITUDE;
        double lonDelta = search.radiusKm()
                / (KM_PER_DEGREE_LATITUDE * Math.max(Math.cos(Math.toRadians(search.latitude())), 0.01));
        ListingSearchCriteria criteria = new ListingSearchCriteria(
                search.latitude() - latDelta, search.latitude() + latDelta,
                search.longitude() - lonDelta, search.longitude() + lonDelta,
                search.bodyType(), search.transmission(), search.fuelType(), search.minSeats(),
                search.maxDailyPrice());

        List<ListingMatch> matches = listings.searchActive(criteria).stream()
                .map(listing -> new ListingMatch(listing,
                        listing.getLocation().distanceKmTo(search.latitude(), search.longitude())))
                .filter(match -> match.distanceKm() <= search.radiusKm())
                .sorted(Comparator.comparingDouble(ListingMatch::distanceKm))
                .toList();

        if (Objects.isNull(search.period()) || matches.isEmpty()) {
            return matches;
        }
        ListingAvailability port = availability.getIfAvailable();
        if (Objects.isNull(port)) {
            return matches;
        }
        Set<UUID> taken = port.unavailableListingIds(
                matches.stream().map(match -> match.listing().getId().value()).toList(),
                search.period().startDate(), search.period().endDate());
        return matches.stream().filter(match -> !taken.contains(match.listing().getId().value())).toList();
    }


    private ListingResponse changeOwn(UUID actor, UUID listingId, Consumer<Listing> change) {
        Listing listing = load(mapper.toListingId(listingId));
        listing.ensureOwnedBy(mapper.toHostId(actor));
        change.accept(listing);
        return mapper.toResponse(listings.save(listing));
    }

    /**
     * A caller with no host record in Listing is not a host account.
     */
    private Host loadHost(HostId id) {
        return hosts.findById(id).orElseThrow(() -> new NotAHostException(id));
    }

    private Listing load(ListingId id) {
        return listings.findById(id).orElseThrow(() -> new ListingNotFoundException(id));
    }

}
