package com.carsharing.listing.application.mapper;

import com.carsharing.listing.application.dto.CarDto;
import com.carsharing.listing.application.dto.CreateListingRequest;
import com.carsharing.listing.application.dto.ListingResponse;
import com.carsharing.listing.application.dto.ListingSearchRequest;
import com.carsharing.listing.application.dto.ListingSearchResultResponse;
import com.carsharing.listing.application.dto.LocationDto;
import com.carsharing.listing.application.dto.MoneyDto;
import com.carsharing.listing.application.dto.RentalTermsDto;
import com.carsharing.listing.application.dto.ReviseListingRequest;
import com.carsharing.listing.application.service.ListingDetails;
import com.carsharing.listing.application.service.ListingMatch;
import com.carsharing.listing.application.service.ListingSearch;
import com.carsharing.listing.domain.model.Car;
import com.carsharing.listing.domain.model.HostId;
import com.carsharing.listing.domain.model.Listing;
import com.carsharing.listing.domain.model.ListingId;
import com.carsharing.listing.domain.model.Location;
import com.carsharing.listing.domain.model.RentalTerms;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.Money;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = SharedMappingConfig.class)
public interface ListingDtoMapper {

    Car toCar(CarDto dto);

    RentalTerms toRentalTerms(RentalTermsDto dto);

    Location toLocation(LocationDto dto);

    /**
     * Money is built through its factory: MapStruct would otherwise treat {@code Money.times(..)} as a property.
     */
    default Money toMoney(MoneyDto dto) {
        return Objects.isNull(dto) ? null : Money.of(dto.amount(), dto.currency());
    }

    ListingDetails toDetails(CreateListingRequest request);

    ListingDetails toDetails(ReviseListingRequest request);

    @Mapping(target = "radiusKm", expression = "java(request.radiusKmOrDefault())")
    @Mapping(target = "period", expression = "java(toPeriod(request))")
    ListingSearch toSearch(ListingSearchRequest request);

    ListingResponse toResponse(Listing listing);

    List<ListingResponse> toResponses(List<Listing> listings);

    ListingSearchResultResponse toResponse(ListingMatch match);

    List<ListingSearchResultResponse> toSearchResponses(List<ListingMatch> matches);

    default DateRange toPeriod(ListingSearchRequest request) {
        if (Objects.isNull(request.startDate()) && Objects.isNull(request.endDate())) {
            return null;
        }
        if (Objects.isNull(request.startDate()) || Objects.isNull(request.endDate())) {
            throw new BusinessRuleViolationException("Give both startDate and endDate, or neither");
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
