package com.carsharing.listing.application.mapper;

import com.carsharing.listing.application.dto.AirportDeliveryDto;
import com.carsharing.listing.application.dto.AirportDeliveryResponse;
import com.carsharing.listing.application.dto.AirportResponse;
import com.carsharing.listing.application.dto.CarDto;
import com.carsharing.listing.application.dto.DeliveryOfferDto;
import com.carsharing.listing.application.dto.DeliveryResponse;
import com.carsharing.listing.application.dto.FeeDto;
import com.carsharing.listing.application.dto.PublicAirportDeliveryResponse;
import com.carsharing.listing.application.dto.PublicDeliveryEstimateResponse;
import com.carsharing.listing.application.dto.PublicDeliveryResponse;
import com.carsharing.listing.domain.enums.Airport;
import com.carsharing.listing.domain.model.AirportDelivery;
import com.carsharing.listing.domain.model.DeliveryOffer;
import com.carsharing.listing.application.dto.CarPhotoDto;
import com.carsharing.listing.application.dto.ListingBrowseRequest;
import com.carsharing.listing.application.dto.ListingCitiesRequest;
import com.carsharing.listing.application.dto.ListingCityResponse;
import com.carsharing.listing.application.dto.CreateListingRequest;
import com.carsharing.listing.application.dto.DescribeCarRequest;
import com.carsharing.listing.application.dto.DescribeVehicleRequest;
import com.carsharing.listing.application.dto.ListingResponse;
import com.carsharing.listing.application.dto.StaffListingRemovalResponse;
import com.carsharing.listing.application.dto.StaffListingResponse;
import com.carsharing.listing.application.dto.StaffListingSummaryResponse;
import com.carsharing.listing.domain.model.ListingRemoval;
import com.carsharing.listing.application.dto.ListingSearchRequest;
import com.carsharing.listing.application.dto.ListingSearchResultResponse;
import com.carsharing.listing.application.dto.LocationDto;
import com.carsharing.listing.application.dto.MoneyDto;
import com.carsharing.listing.application.dto.PublicHostResponse;
import com.carsharing.listing.application.dto.PublicListingResponse;
import com.carsharing.listing.application.dto.PublicLocationResponse;
import com.carsharing.listing.application.dto.ChangeMileageRequest;
import com.carsharing.listing.application.dto.RentalTermsDto;
import com.carsharing.listing.application.dto.SetAvailabilityRequest;
import com.carsharing.listing.application.service.ListingBrowse;
import com.carsharing.listing.application.service.ListingDetails;
import com.carsharing.listing.application.service.ListingMatch;
import com.carsharing.listing.application.service.ListingSearch;
import com.carsharing.listing.domain.model.ApproximateLocation;
import com.carsharing.listing.domain.model.Availability;
import com.carsharing.listing.domain.model.Car;
import com.carsharing.listing.domain.model.DeliveryEstimate;
import com.carsharing.listing.domain.model.CarPhoto;
import com.carsharing.listing.domain.model.CarCondition;
import com.carsharing.listing.domain.model.CarSpecs;
import com.carsharing.listing.domain.model.HostId;
import com.carsharing.listing.domain.model.HostProfile;
import com.carsharing.listing.domain.model.ImageId;
import com.carsharing.listing.domain.model.Listing;
import com.carsharing.listing.domain.model.ListingId;
import com.carsharing.listing.domain.model.Location;
import com.carsharing.listing.domain.model.Mileage;
import com.carsharing.listing.domain.model.RentalTerms;
import com.carsharing.listing.domain.model.SafetyStandardsAcknowledgement;
import com.carsharing.listing.domain.repository.CityCount;
import com.carsharing.listing.domain.repository.ListingBrowseCriteria;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.Money;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.mapstruct.Context;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = SharedMappingConfig.class, imports = SafetyStandardsAcknowledgement.class)
public interface ListingDtoMapper {

    // --- Requests to domain values --------------------------------------------------------------------------------

    Car toCar(CarDto dto);

    CarSpecs toSpecs(CarDto dto);

    Car toCar(DescribeCarRequest request);

    CarCondition toCondition(DescribeCarRequest request);

    CarSpecs toSpecs(DescribeVehicleRequest request);

    Availability toAvailability(SetAvailabilityRequest request);

    RentalTerms toRentalTerms(RentalTermsDto dto);

    /** Extra mileage v1: {@code null} (no choice sent) stays {@code null}; no limit is unlimited. */
    default Mileage toMileage(ChangeMileageRequest request) {
        return Objects.isNull(request) ? null
                : new Mileage(request.dailyMileageLimit(), toMoney(request.extraKmFee()));
    }

    Location toLocation(LocationDto dto);

    /**
     * Money is built through its factory: MapStruct would otherwise treat {@code Money.times(..)} as a property.
     */
    default Money toMoney(MoneyDto dto) {
        return Objects.isNull(dto) ? null : Money.of(dto.amount(), dto.currency());
    }

    /** {@code null} when the host does not deliver to addresses; a fee per km of 0 means none. */
    default DeliveryOffer toDeliveryOffer(DeliveryOfferDto dto) {
        if (Objects.isNull(dto)) {
            return null;
        }
        return new DeliveryOffer(dto.radiusKm(), toMoney(dto.baseFee()), toMoney(dto.feePerKm()), dto.freeFromDays());
    }

    default List<AirportDelivery> toAirportDeliveries(List<AirportDeliveryDto> dtos) {
        return Objects.requireNonNullElse(dtos, List.<AirportDeliveryDto>of()).stream()
                .map(dto -> AirportDelivery.of(dto.airport(), toMoney(dto.fee()), dto.handover(), dto.instructions()))
                .toList();
    }

    default Money toMoney(FeeDto dto) {
        return Objects.isNull(dto) ? null : Money.of(dto.amount(), dto.currency());
    }

    default FeeDto toFee(Money money) {
        return Objects.isNull(money) ? null : new FeeDto(money.amount(), money.currency());
    }

    default DeliveryOfferDto toDto(DeliveryOffer offer) {
        return Objects.isNull(offer) ? null : new DeliveryOfferDto(offer.radiusKm(), toFee(offer.baseFee()),
                toFee(offer.feePerKm()), offer.freeFromDays());
    }

    default DeliveryResponse toDeliveryResponse(Listing listing) {
        return new DeliveryResponse(toDto(listing.getDelivery()), listing.getAirportDeliveries().stream()
                .map(offer -> new AirportDeliveryResponse(offer.airport().name(), offer.airport().displayName(),
                        offer.airport().city(), toFee(offer.fee()), offer.handover().name(), offer.instructions()))
                .toList());
    }

    default PublicDeliveryResponse toPublicDelivery(Listing listing) {
        return new PublicDeliveryResponse(toDto(listing.getDelivery()), listing.getAirportDeliveries().stream()
                .map(this::toPublicAirport)
                .toList());
    }

    default PublicAirportDeliveryResponse toPublicAirport(AirportDelivery offer) {
        Airport airport = offer.airport();
        return new PublicAirportDeliveryResponse(airport.name(), airport.displayName(), airport.city(),
                airport.latitude(), airport.longitude(), toFee(offer.fee()), offer.handover().name());
    }

    default PublicAirportDeliveryResponse toPublicAirport(ListingMatch match) {
        return Objects.isNull(match.airport()) ? null
                : match.listing().airportDelivery(match.airport()).map(this::toPublicAirport).orElse(null);
    }

    default PublicDeliveryEstimateResponse toPublicDeliveryEstimate(DeliveryEstimate estimate) {
        return Objects.isNull(estimate) ? null
                : new PublicDeliveryEstimateResponse(estimate.distanceKm(), toFee(estimate.fee()), estimate.freeFromDays());
    }

    default List<AirportResponse> toAirportResponses(List<Airport> airports) {
        return airports.stream().map(airport -> new AirportResponse(airport.name(), airport.displayName(),
                airport.city(), airport.latitude(), airport.longitude())).toList();
    }

    default List<ImageId> toImageIds(List<UUID> ids) {
        return Objects.requireNonNullElse(ids, List.<UUID>of()).stream().map(ImageId::new).toList();
    }

    @Mapping(target = "specs", source = "car")
    ListingDetails toDetails(CreateListingRequest request);

    @Mapping(target = "radiusKm", expression = "java(request.radiusKmOrDefault())")
    @Mapping(target = "period", expression = "java(toPeriod(request))")
    @Mapping(target = "deliveryOnly", expression = "java(Boolean.TRUE.equals(request.delivery()))")
    ListingSearch toSearch(ListingSearchRequest request);

    @Mapping(target = "criteria", source = "request")
    @Mapping(target = "order", expression = "java(request.sortOrDefault())")
    @Mapping(target = "limit", expression = "java(request.limitOrDefault())")
    ListingBrowse toBrowse(ListingBrowseRequest request);

    ListingBrowseCriteria toCriteria(ListingBrowseRequest request);

    @Mapping(target = "city", ignore = true)
    ListingBrowseCriteria toCriteria(ListingCitiesRequest request);

    List<ListingCityResponse> toCityResponses(List<CityCount> cities);

    // --- Aggregate to responses -----------------------------------------------------------------------------------

    @Mapping(target = "nextStep", expression = "java(listing.nextStep().orElse(null))")
    @Mapping(target = "requiredSafetyStandardsVersion",
            expression = "java(SafetyStandardsAcknowledgement.CURRENT_VERSION)")
    @Mapping(target = "delivery", expression = "java(toDeliveryResponse(listing))")
    ListingResponse toResponse(Listing listing);

    List<ListingResponse> toResponses(List<Listing> listings);

    // --- Staff (support v6) -------------------------------------------------------------------------------------

    @Mapping(target = "listing", expression = "java(toResponse(listing))")
    @Mapping(target = "removal", source = "removal")
    StaffListingResponse toStaffResponse(Listing listing);

    StaffListingRemovalResponse toStaffRemoval(ListingRemoval removal);

    @Mapping(target = "id", source = "id.value")
    @Mapping(target = "hostId", source = "hostId.value")
    @Mapping(target = "carName", expression = "java(listing.carName())")
    @Mapping(target = "city", source = "location.city")
    @Mapping(target = "thumbnailUrl", expression = "java(listing.thumbnailUrl())")
    StaffListingSummaryResponse toStaffSummary(Listing listing);

    /**
     * What anyone may see of an active listing: no host id, plate, VIN, street address, exact pick-up spot or listing
     * steps. The location is the car's approximate area.
     */
    @Mapping(target = "host", ignore = true)
    @Mapping(target = "location", expression = "java(toPublicLocation(listing.approximateLocation()))")
    @Mapping(target = "delivery", expression = "java(toPublicDelivery(listing))")
    PublicListingResponse toPublicResponse(Listing listing);

    /** The car page: the public listing with its host's first name and photo thumbnail (no host id). */
    @Mapping(target = "host", expression = "java(java.util.Objects.isNull(host) ? null : toPublicHost(host))")
    @Mapping(target = "location", expression = "java(toPublicLocation(listing.approximateLocation()))")
    @Mapping(target = "delivery", expression = "java(toPublicDelivery(listing))")
    PublicListingResponse toPublicResponse(Listing listing, @Context HostProfile host);

    PublicLocationResponse toPublicLocation(ApproximateLocation location);

    @Mapping(target = "photoUrl", source = "photoThumbnailUrl")
    PublicHostResponse toPublicHost(HostProfile host);

    List<PublicListingResponse> toPublicResponses(List<Listing> listings);

    @Mapping(target = "processed", expression = "java(photo.processed())")
    @Mapping(target = "thumbnailUrl", source = "urls.thumbnailUrl")
    @Mapping(target = "smallUrl", source = "urls.smallUrl")
    @Mapping(target = "mediumUrl", source = "urls.mediumUrl")
    @Mapping(target = "largeUrl", source = "urls.largeUrl")
    CarPhotoDto toDto(CarPhoto photo);

    @Mapping(target = "airport", expression = "java(toPublicAirport(match))")
    @Mapping(target = "delivery", expression = "java(toPublicDeliveryEstimate(match.delivery()))")
    ListingSearchResultResponse toResponse(ListingMatch match);

    List<ListingSearchResultResponse> toSearchResponses(List<ListingMatch> matches);

    /** Both dates or neither is checked by {@code ListingSearchRequest}'s validation before this runs. */
    default DateRange toPeriod(ListingSearchRequest request) {
        if (Objects.isNull(request.startDate())) {
            return null;
        }
        return DateRange.of(request.startDate(), request.endDate());
    }

    default UUID toUuid(ListingId id) {
        return id.value();
    }

    default UUID toUuid(HostId id) {
        return id.value();
    }

    default ListingId toListingId(UUID id) {
        return new ListingId(id);
    }

    default HostId toHostId(UUID id) {
        return new HostId(id);
    }
}
