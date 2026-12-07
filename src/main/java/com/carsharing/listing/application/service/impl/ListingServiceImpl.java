package com.carsharing.listing.application.service.impl;

import com.carsharing.listing.ListingAvailability;
import com.carsharing.listing.application.dto.AcknowledgeSafetyStandardsRequest;
import com.carsharing.listing.application.dto.ArrangePhotosRequest;
import com.carsharing.listing.application.dto.DescribeCarRequest;
import com.carsharing.listing.application.dto.DescribeVehicleRequest;
import com.carsharing.listing.application.dto.SetAvailabilityRequest;
import com.carsharing.listing.application.dto.SetGoalsRequest;
import com.carsharing.listing.application.dto.SetMonthlyTripsRequest;
import com.carsharing.listing.domain.model.ImageId;
import com.carsharing.listing.domain.repository.HostImageRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Year;
import java.util.Optional;
import com.carsharing.listing.application.dto.ChangePriceRequest;
import com.carsharing.listing.application.dto.CreateListingRequest;
import com.carsharing.listing.application.dto.ListingBrowseRequest;
import com.carsharing.listing.application.dto.ListingCitiesRequest;
import com.carsharing.listing.application.dto.ListingCityResponse;
import com.carsharing.listing.application.dto.ListingResponse;
import com.carsharing.listing.application.dto.ListingSearchRequest;
import com.carsharing.listing.application.dto.ListingSearchResultResponse;
import com.carsharing.listing.application.dto.PublicListingResponse;
import com.carsharing.listing.application.dto.ReviseListingRequest;
import com.carsharing.listing.application.mapper.ListingDtoMapper;
import com.carsharing.listing.application.service.IListingService;
import com.carsharing.listing.application.service.ListingBrowse;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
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
    private final HostImageRepository hostImages;
    private final ListingDtoMapper mapper;
    private final Clock clock;

    // --- Listing a car step by step -----------------------------------------------------------------------------

    @Override
    public ListingResponse start(UUID actor) {
        HostId hostId = mapper.toHostId(actor);
        return mapper.toResponse(listings.save(Listing.start(hostId, hosts.findById(hostId))));
    }

    @Override
    public ListingResponse describeCar(UUID actor, UUID listingId, DescribeCarRequest request) {
        return changeOwn(actor, listingId, listing -> listing.describeCar(mapper.toCar(request),
                mapper.toCondition(request), mapper.toLocation(request.location()), Year.now(clock).getValue()));
    }

    @Override
    public ListingResponse setGoals(UUID actor, UUID listingId, SetGoalsRequest request) {
        return changeOwn(actor, listingId, listing -> listing.setGoals(request.goals(), request.carUsage()));
    }

    @Override
    public ListingResponse setMonthlyTrips(UUID actor, UUID listingId, SetMonthlyTripsRequest request) {
        return changeOwn(actor, listingId, listing -> listing.setMonthlySharingTarget(request.target()));
    }

    @Override
    public ListingResponse setAvailability(UUID actor, UUID listingId, SetAvailabilityRequest request) {
        return changeOwn(actor, listingId, listing -> listing.setAvailability(mapper.toAvailability(request),
                mapper.toMoney(request.dailyPrice())));
    }

    @Override
    public ListingResponse describeVehicle(UUID actor, UUID listingId, DescribeVehicleRequest request) {
        return changeOwn(actor, listingId, listing -> listing.describeVehicle(mapper.toSpecs(request),
                request.features(), request.description()));
    }

    @Override
    public ListingResponse arrangePhotos(UUID actor, UUID listingId, ArrangePhotosRequest request) {
        List<ImageId> imageIds = mapper.toImageIds(request.photoIds());
        return changeOwn(actor, listingId,
                listing -> listing.arrangePhotos(imageIds, hostImages.findAllByIdIn(imageIds)));
    }

    @Override
    public ListingResponse acknowledgeSafetyStandards(UUID actor, UUID listingId,
                                                      AcknowledgeSafetyStandardsRequest request) {
        return changeOwn(actor, listingId,
                listing -> listing.acknowledgeSafetyStandards(request.version(), LocalDate.now(clock)));
    }

    // --- Creating in one go -------------------------------------------------------------------------------------

    @Override
    public ListingResponse createDraft(UUID actor, CreateListingRequest request) {
        HostId hostId = mapper.toHostId(actor);
        Host host = loadHost(hostId);
        ListingDetails details = mapper.toDetails(request);
        Listing listing = Listing.draft(host, details.car(), details.specs(), details.features(),
                details.rentalTerms(), details.location(), mapper.toMoney(request.dailyPrice()), details.photoUrls(),
                Year.now(clock).getValue());
        return mapper.toResponse(listings.save(listing));
    }

    @Override
    public ListingResponse reviseDetails(UUID actor, UUID listingId, ReviseListingRequest request) {
        ListingDetails details = mapper.toDetails(request);
        return changeOwn(actor, listingId, listing -> {
            listing.updateCarDetails(details.car(), details.specs(), Year.now(clock).getValue());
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

    // --- Lifecycle ----------------------------------------------------------------------------------------------

    /** Loads Listing's view of the host (empty while the host account is not activated); the listing decides. */
    @Override
    public ListingResponse publish(UUID actor, UUID listingId) {
        Optional<Host> host = hosts.findById(mapper.toHostId(actor));
        return changeOwn(actor, listingId, listing -> listing.publish(host));
    }

    @Override
    public ListingResponse pause(UUID actor, UUID listingId) {
        return changeOwn(actor, listingId, Listing::pause);
    }

    @Override
    public ListingResponse resume(UUID actor, UUID listingId) {
        Host host = loadHost(mapper.toHostId(actor));
        return changeOwn(actor, listingId, listing -> listing.resume(host));
    }

    @Override
    public ListingResponse delist(UUID actor, UUID listingId) {
        return changeOwn(actor, listingId, Listing::delist);
    }

    // --- Reading ------------------------------------------------------------------------------------------------

    /** Only active listings are public; any other status is "not found" for everyone but the owner. */
    @Transactional(readOnly = true)
    @Override
    public PublicListingResponse getListing(UUID listingId) {
        ListingId id = mapper.toListingId(listingId);
        Listing listing = load(id);
        if (!listing.isActive()) {
            throw new ListingNotFoundException(id);
        }
        return mapper.toPublicResponse(listing);
    }

    @Transactional(readOnly = true)
    @Override
    public ListingResponse getMine(UUID actor, UUID listingId) {
        Listing listing = load(mapper.toListingId(listingId));
        listing.ensureOwnedBy(mapper.toHostId(actor));
        return mapper.toResponse(listing);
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

    @Transactional(readOnly = true)
    @Override
    public List<PublicListingResponse> browse(ListingBrowseRequest request) {
        ListingBrowse browse = mapper.toBrowse(request);
        return mapper.toPublicResponses(listings.browseActive(browse.criteria(), browse.order(), browse.limit()));
    }

    /**
     * Counts in memory: fine for now, and no JPA query in the domain. Host-typed city names are grouped without case
     * and surrounding spaces; the first spelling seen is shown.
     */
    @Transactional(readOnly = true)
    @Override
    public List<ListingCityResponse> cities(ListingCitiesRequest request) {
        Map<String, String> spelling = new LinkedHashMap<>();
        Map<String, Long> counts = new LinkedHashMap<>();
        listings.findActive(mapper.toCriteria(request)).stream()
                .map(Listing::getLocation)
                .filter(Objects::nonNull)
                .map(location -> location.city().strip())
                .forEach(city -> {
                    String key = city.toLowerCase(Locale.ROOT);
                    spelling.putIfAbsent(key, city);
                    counts.merge(key, 1L, Long::sum);
                });
        return counts.entrySet().stream()
                .map(entry -> new ListingCityResponse(spelling.get(entry.getKey()), entry.getValue()))
                .sorted(Comparator.comparingLong(ListingCityResponse::listingCount).reversed()
                        .thenComparing(ListingCityResponse::city))
                .limit(request.limitOrDefault())
                .toList();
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
