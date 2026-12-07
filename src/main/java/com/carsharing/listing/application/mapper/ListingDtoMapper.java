package com.carsharing.listing.application.mapper;

import com.carsharing.listing.application.dto.CarDto;
import com.carsharing.listing.application.dto.CarPhotoDto;
import com.carsharing.listing.application.dto.ListingBrowseRequest;
import com.carsharing.listing.application.dto.ListingCitiesRequest;
import com.carsharing.listing.application.dto.ListingCityResponse;
import com.carsharing.listing.application.dto.CreateListingRequest;
import com.carsharing.listing.application.dto.DescribeCarRequest;
import com.carsharing.listing.application.dto.DescribeVehicleRequest;
import com.carsharing.listing.application.dto.ListingResponse;
import com.carsharing.listing.application.dto.ListingSearchRequest;
import com.carsharing.listing.application.dto.ListingSearchResultResponse;
import com.carsharing.listing.application.dto.LocationDto;
import com.carsharing.listing.application.dto.MoneyDto;
import com.carsharing.listing.application.dto.PublicHostResponse;
import com.carsharing.listing.application.dto.PublicListingResponse;
import com.carsharing.listing.application.dto.PublicLocationResponse;
import com.carsharing.listing.application.dto.RentalTermsDto;
import com.carsharing.listing.application.dto.SetAvailabilityRequest;
import com.carsharing.listing.application.service.ListingBrowse;
import com.carsharing.listing.application.service.ListingDetails;
import com.carsharing.listing.application.service.ListingMatch;
import com.carsharing.listing.application.service.ListingSearch;
import com.carsharing.listing.domain.model.ApproximateLocation;
import com.carsharing.listing.domain.model.Availability;
import com.carsharing.listing.domain.model.Car;
import com.carsharing.listing.domain.model.CarPhoto;
import com.carsharing.listing.domain.model.CarCondition;
import com.carsharing.listing.domain.model.CarSpecs;
import com.carsharing.listing.domain.model.HostId;
import com.carsharing.listing.domain.model.HostProfile;
import com.carsharing.listing.domain.model.ImageId;
import com.carsharing.listing.domain.model.Listing;
import com.carsharing.listing.domain.model.ListingId;
import com.carsharing.listing.domain.model.Location;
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

    Location toLocation(LocationDto dto);

    /**
     * Money is built through its factory: MapStruct would otherwise treat {@code Money.times(..)} as a property.
     */
    default Money toMoney(MoneyDto dto) {
        return Objects.isNull(dto) ? null : Money.of(dto.amount(), dto.currency());
    }

    default List<ImageId> toImageIds(List<UUID> ids) {
        return Objects.requireNonNullElse(ids, List.<UUID>of()).stream().map(ImageId::new).toList();
    }

    @Mapping(target = "specs", source = "car")
    ListingDetails toDetails(CreateListingRequest request);

    @Mapping(target = "radiusKm", expression = "java(request.radiusKmOrDefault())")
    @Mapping(target = "period", expression = "java(toPeriod(request))")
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
    ListingResponse toResponse(Listing listing);

    List<ListingResponse> toResponses(List<Listing> listings);

    /**
     * What anyone may see of an active listing: no host id, plate, VIN, street address, exact pick-up spot or listing
     * steps. The location is the car's approximate area.
     */
    @Mapping(target = "host", ignore = true)
    @Mapping(target = "location", expression = "java(toPublicLocation(listing.approximateLocation()))")
    PublicListingResponse toPublicResponse(Listing listing);

    /** The car page: the public listing with its host's first name and photo thumbnail (no host id). */
    @Mapping(target = "host", expression = "java(java.util.Objects.isNull(host) ? null : toPublicHost(host))")
    @Mapping(target = "location", expression = "java(toPublicLocation(listing.approximateLocation()))")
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
