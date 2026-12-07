package com.carsharing.inspections.application.mapper;

import com.carsharing.inspections.application.dto.InspectionPhotoResponse;
import com.carsharing.inspections.application.dto.NewDamageRequest;
import com.carsharing.inspections.application.dto.NewDamageResponse;
import com.carsharing.inspections.application.dto.RecordDashboardRequest;
import com.carsharing.inspections.application.dto.TripInspectionResponse;
import com.carsharing.inspections.domain.enums.InspectionStage;
import com.carsharing.inspections.domain.enums.PhotoSlot;
import com.carsharing.inspections.domain.model.BookingId;
import com.carsharing.inspections.domain.model.CarDamageId;
import com.carsharing.inspections.domain.model.DamageNote;
import com.carsharing.inspections.domain.model.DashboardReading;
import com.carsharing.inspections.domain.model.ImageId;
import com.carsharing.inspections.domain.model.InspectionPhoto;
import com.carsharing.inspections.domain.model.NewDamage;
import com.carsharing.inspections.domain.model.RenterId;
import com.carsharing.inspections.domain.model.TripInspection;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.inspections.application.dto.ParkingSpotRequest;
import com.carsharing.inspections.domain.model.ParkingSpot;
import com.carsharing.shared.infrastructure.config.SharedMappingConfig;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(config = SharedMappingConfig.class)
public interface TripInspectionDtoMapper {

    @Mapping(target = "id", source = "id.value")
    @Mapping(target = "bookingId", source = "bookingId.value")
    @Mapping(target = "listingId", source = "listingId.value")
    @Mapping(target = "stillThereIds", source = "stillThereDamageIds")
    @Mapping(target = "photos", source = "photos")
    @Mapping(target = "odometerKm", source = "dashboard.odometerKm")
    @Mapping(target = "fuelLevelEighths", source = "dashboard.fuelLevelEighths")
    @Mapping(target = "completedSteps", expression = "java(inspection.completedSteps().stream().map(Enum::name).toList())")
    @Mapping(target = "missing", expression = "java(inspection.missing())")
    @Mapping(target = "parkingSpotRequired", expression = "java(inspection.needsParkingSpot())")
    @Mapping(target = "parkingPhotoRequired", expression = "java(inspection.needsParkingPhoto())")
    TripInspectionResponse toResponse(TripInspection inspection);

    List<TripInspectionResponse> toResponses(List<TripInspection> inspections);

    @Mapping(target = "processed", expression = "java(photo.processed())")
    @Mapping(target = "thumbnailUrl", source = "urls.thumbnailUrl")
    @Mapping(target = "mediumUrl", source = "urls.mediumUrl")
    @Mapping(target = "largeUrl", source = "urls.largeUrl")
    InspectionPhotoResponse toResponse(InspectionPhoto photo);

    NewDamageResponse toResponse(NewDamage damage);

    DashboardReading toReading(RecordDashboardRequest request);

    DamageNote toNote(NewDamageRequest request);

    default List<DamageNote> toNotes(List<NewDamageRequest> requests) {
        return Objects.requireNonNullElse(requests, List.<NewDamageRequest>of()).stream().map(this::toNote).toList();
    }

    default List<CarDamageId> toDamageIds(List<UUID> ids) {
        return Objects.requireNonNullElse(ids, List.<UUID>of()).stream().map(CarDamageId::new).toList();
    }

    default ParkingSpot toParkingSpot(ParkingSpotRequest request) {
        return new ParkingSpot(request.latitude(), request.longitude(), request.note());
    }

    default BookingId toBookingId(UUID id) {
        return new BookingId(id);
    }

    default RenterId toRenterId(UUID id) {
        return new RenterId(id);
    }

    default ImageId toImageId(UUID id) {
        return new ImageId(id);
    }

    default List<ImageId> toImageIds(List<UUID> ids) {
        return Objects.requireNonNullElse(ids, List.<UUID>of()).stream().map(ImageId::new).toList();
    }

    /** {@code check-in} or {@code check-out} in the path. */
    default InspectionStage toStage(String stage) {
        return parse(InspectionStage.class, stage, "inspection");
    }

    /** {@code front}, {@code left}, {@code back}, {@code right}, {@code interior-front}, {@code interior-back}, {@code trunk}. */
    default PhotoSlot toSlot(String slot) {
        return parse(PhotoSlot.class, slot, "photo");
    }

    private static <E extends Enum<E>> E parse(Class<E> type, String value, String what) {
        try {
            return Enum.valueOf(type, value.strip().toUpperCase(Locale.ROOT).replace('-', '_'));
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new BusinessRuleViolationException("Unknown %s: %s".formatted(what, value));
        }
    }
}
