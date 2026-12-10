package com.carsharing.listing.application.service.impl;

import com.carsharing.listing.ListingAvailability;
import com.carsharing.listing.TripsUnderWay;
import com.carsharing.listing.application.dto.AcknowledgeSafetyStandardsRequest;
import com.carsharing.listing.application.dto.ArrangePhotosRequest;
import com.carsharing.listing.application.dto.DescribeCarRequest;
import com.carsharing.listing.application.dto.DescribeVehicleRequest;
import com.carsharing.listing.application.dto.SetAvailabilityRequest;
import com.carsharing.listing.application.dto.SetGoalsRequest;
import com.carsharing.listing.application.dto.SetMonthlyTripsRequest;
import com.carsharing.listing.domain.model.ImageId;
import com.carsharing.listing.domain.repository.HostImageRepository;
import com.carsharing.listing.domain.repository.HostProfileRepository;
import com.carsharing.shared.domain.ServiceUnavailableException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.Year;
import java.util.Optional;
import com.carsharing.listing.application.dto.AirportResponse;
import com.carsharing.listing.application.dto.ChangeDeliveryRequest;
import com.carsharing.listing.application.dto.ChangePriceRequest;
import com.carsharing.listing.application.dto.ChangeMileageRequest;
import com.carsharing.listing.application.dto.ChangeSecurityDepositRequest;
import com.carsharing.listing.domain.enums.Airport;
import java.util.LinkedHashMap;
import java.util.Map;
import com.carsharing.listing.application.dto.CreateListingRequest;
import com.carsharing.listing.application.dto.ListingBrowseRequest;
import com.carsharing.listing.application.dto.ListingCitiesRequest;
import com.carsharing.listing.application.dto.ListingCityResponse;
import com.carsharing.listing.application.dto.ListingResponse;
import com.carsharing.listing.application.dto.ListingSearchRequest;
import com.carsharing.listing.application.dto.ListingSearchResultResponse;
import com.carsharing.listing.application.dto.PublicListingResponse;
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
import com.carsharing.listing.domain.model.DeliveryOffer;
import com.carsharing.listing.domain.model.SearchArea;
import com.carsharing.listing.domain.repository.HostRepository;
import com.carsharing.listing.domain.repository.ListingRepository;
import com.carsharing.listing.domain.repository.ListingSearchCriteria;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Consumer;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases of the Listing module. Takes request records, returns response records; mapping to and from the
 * domain happens here (MapStruct), so controllers never see aggregates. Orchestrates; the rules live in {@link Listing}.
 */
@Slf4j
@Service
@Transactional
@RequiredArgsConstructor
public class ListingServiceImpl implements IListingService {

    private final ListingRepository listings;
    private final HostRepository hosts;
    private final ListingAvailability availability;
    private final TripsUnderWay tripsUnderWay;
    private final HostImageRepository hostImages;
    private final HostProfileRepository hostProfiles;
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
                mapper.toMoney(request.dailyPrice()), mapper.toMileage(request.mileage())));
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
        List<ImageId> photoIds = mapper.toImageIds(request.photoIds());
        Listing listing = Listing.draft(host, details.car(), details.specs(), details.features(),
                details.rentalTerms(), details.location(), mapper.toMoney(request.dailyPrice()), photoIds,
                hostImages.findAllByIdIn(photoIds), Year.now(clock).getValue());
        return mapper.toResponse(listings.save(listing));
    }

    @Override
    public ListingResponse changeDailyPrice(UUID actor, UUID listingId, ChangePriceRequest request) {
        return changeOwn(actor, listingId, listing -> listing.changeDailyPrice(mapper.toMoney(request.dailyPrice())));
    }

    @Override
    public ListingResponse changeSecurityDeposit(UUID actor, UUID listingId, ChangeSecurityDepositRequest request) {
        return changeOwn(actor, listingId, listing -> listing.changeSecurityDeposit(
                Objects.isNull(request.amount()) ? null : mapper.toMoney(request.amount())));
    }

    @Override
    public ListingResponse changeMileage(UUID actor, UUID listingId, ChangeMileageRequest request) {
        return changeOwn(actor, listingId, listing -> listing.changeMileage(mapper.toMileage(request)));
    }

    @Override
    public ListingResponse changeDelivery(UUID actor, UUID listingId, ChangeDeliveryRequest request) {
        return changeOwn(actor, listingId, listing -> listing.changeDelivery(mapper.toDeliveryOffer(request.address()),
                mapper.toAirportDeliveries(request.airports())));
    }

    @Transactional(readOnly = true)
    @Override
    public List<AirportResponse> airports() {
        return mapper.toAirportResponses(List.of(Airport.values()));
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
        return changeOwn(actor, listingId,
                listing -> listing.delist(tripsUnderWay.carIsOnTrip(listing.getId().value())));
    }

    // --- Reading ------------------------------------------------------------------------------------------------

    @Transactional(readOnly = true)
    @Override
    public PublicListingResponse getListing(UUID listingId) {
        Listing listing = load(mapper.toListingId(listingId));
        listing.ensurePubliclyVisible();
        return mapper.toPublicResponse(listing, hostProfiles.findById(listing.getHostId()).orElse(null));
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
     * Cities with active listings, counted in the database: host-typed names are grouped without case and
     * surrounding spaces, most listings first.
     */
    @Transactional(readOnly = true)
    @Override
    public List<ListingCityResponse> cities(ListingCitiesRequest request) {
        return mapper.toCityResponses(listings.countActiveByCity(mapper.toCriteria(request), request.limitOrDefault()));
    }

    /**
     * Active listings for a searched area, optionally free for the whole period, nearest pick-up first: the cars
     * located in the area, plus the cars that come to it (delivery v1 and v2): cars whose host delivers to the
     * searched point from outside the area, and cars handed over at an airport in the area. Every car keeps its own
     * public area as its location; the match says how it comes (`airport`, `delivery`). The area and its rules are
     * the domain's ({@link SearchArea}); free dates are Booking's answer, asked through {@link ListingAvailability}
     * (a query port that Listing owns and Booking implements; one hop, no chain).
     */
    private List<ListingMatch> search(ListingSearch search) {
        SearchArea area = new SearchArea(search.latitude(), search.longitude(), search.radiusKm());
        ListingSearchCriteria criteria = ListingSearchCriteria.within(area, search.bodyType(), search.transmission(),
                search.fuelType(), search.minSeats(), search.maxDailyPrice());
        List<Airport> airports = area.airportsInside();

        Map<ListingId, ListingMatch> found = new LinkedHashMap<>();
        listings.searchActive(criteria).stream()
                .map(listing -> matchOf(listing, airports, area))
                .filter(match -> area.covers(match.distanceKm()))
                .forEach(match -> found.put(match.listing().getId(), match));
        // Cars from outside the area whose host delivers to the searched point (no radius is over 50 km).
        SearchArea reach = new SearchArea(area.latitude(), area.longitude(),
                Math.min(area.radiusKm() + DeliveryOffer.MAX_RADIUS_KM, SearchArea.MAX_RADIUS_KM));
        listings.searchActive(criteria.deliveringAddressesWithin(reach)).stream()
                .filter(listing -> !found.containsKey(listing.getId()))
                .map(listing -> matchOf(listing, airports, area))
                .filter(match -> Objects.nonNull(match.delivery()))
                .forEach(match -> found.put(match.listing().getId(), match));
        // Cars from elsewhere that the host hands over at an airport in the area.
        if (!airports.isEmpty()) {
            listings.searchActive(criteria.deliveringToAnyOf(airports)).stream()
                    .filter(listing -> !found.containsKey(listing.getId()))
                    .map(listing -> matchOf(listing, airports, area))
                    .filter(match -> Objects.nonNull(match.airport()))
                    .forEach(match -> found.put(match.listing().getId(), match));
        }
        List<ListingMatch> matches = found.values().stream()
                .filter(match -> !search.deliveryOnly()
                        || Objects.nonNull(match.airport()) || Objects.nonNull(match.delivery()))
                .sorted(Comparator.comparingDouble(match -> match.reachKm(
                        Objects.isNull(match.airport()) ? 0 : area.distanceKmTo(match.airport()))))
                .toList();

        if (Objects.isNull(search.period()) || matches.isEmpty()) {
            return matches;
        }
        Set<UUID> taken;
        try {
            taken = availability.unavailableListingIds(
                    matches.stream().map(match -> match.listing().getId().value()).toList(),
                    search.period().startDate(), search.period().endDate());
        } catch (ServiceUnavailableException bookingDidNotAnswer) {
            // D2: the search still answers; the dates are checked when the renter books.
            log.warn("Searching without the date filter: {}", bookingDidNotAnswer.getMessage());
            return matches.stream().map(ListingMatch::datesUnchecked).toList();
        }
        return matches.stream().filter(match -> !taken.contains(match.listing().getId().value())).toList();
    }

    /** How a listing answers this search: its distance, an airport in the area, and delivery to the centre. */
    private static ListingMatch matchOf(Listing listing, List<Airport> airports, SearchArea area) {
        return new ListingMatch(listing, area.distanceKmTo(listing.approximateLocation()),
                nearestAirportOf(listing, airports, area),
                listing.deliveryEstimateTo(area.latitude(), area.longitude()).orElse(null));
    }

    /** The airport in the area nearest to its centre that the host hands this car over at, or {@code null}. */
    private static Airport nearestAirportOf(Listing listing, List<Airport> airports, SearchArea area) {
        return airports.stream()
                .filter(airport -> listing.airportDelivery(airport).isPresent())
                .min(Comparator.comparingDouble(area::distanceKmTo))
                .orElse(null);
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
