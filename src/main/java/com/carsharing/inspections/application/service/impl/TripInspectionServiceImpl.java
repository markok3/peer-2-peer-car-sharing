package com.carsharing.inspections.application.service.impl;

import com.carsharing.inspections.application.config.InspectionProperties;
import com.carsharing.inspections.application.dto.AttachPhotoRequest;
import com.carsharing.inspections.application.dto.ParkingSpotRequest;
import com.carsharing.inspections.application.dto.RecordDashboardRequest;
import com.carsharing.inspections.application.dto.ReportDamageRequest;
import com.carsharing.inspections.application.dto.TripInspectionResponse;
import com.carsharing.inspections.application.mapper.TripInspectionDtoMapper;
import com.carsharing.inspections.application.service.ITripInspectionService;
import com.carsharing.inspections.domain.enums.InspectionStage;
import com.carsharing.inspections.domain.exception.TripInspectionNotFoundException;
import com.carsharing.inspections.domain.exception.TripNotFoundException;
import com.carsharing.inspections.domain.model.BookingId;
import com.carsharing.inspections.domain.model.CarDamage;
import com.carsharing.inspections.domain.model.DamageNote;
import com.carsharing.inspections.domain.model.ImageId;
import com.carsharing.inspections.domain.model.InspectionId;
import com.carsharing.inspections.domain.model.RenterId;
import com.carsharing.inspections.domain.model.Trip;
import com.carsharing.inspections.domain.model.TripInspection;
import com.carsharing.inspections.domain.repository.CarDamageRepository;
import com.carsharing.inspections.domain.repository.RenterImageRepository;
import com.carsharing.inspections.domain.repository.TripInspectionRepository;
import com.carsharing.inspections.domain.repository.TripRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Use cases of Trip inspections (see {@link ITripInspectionService}). Orchestrates; the rules live in
 * {@link TripInspection} and {@link Trip}.
 */
@Service
@Transactional
@RequiredArgsConstructor
public class TripInspectionServiceImpl implements ITripInspectionService {

    private final TripInspectionRepository inspections;
    private final RenterImageRepository renterImages;
    private final CarDamageRepository carDamages;
    private final TripRepository trips;
    private final TripInspectionDtoMapper mapper;
    private final Clock clock;
    private final InspectionProperties properties;

    @Override
    @Transactional(readOnly = true)
    public List<TripInspectionResponse> inspectionsOf(UUID actor, UUID bookingId) {
        List<TripInspection> found = inspections.findByBookingId(mapper.toBookingId(bookingId));
        found.forEach(inspection -> inspection.ensureVisibleTo(actor));
        return mapper.toResponses(found);
    }

    @Override
    @Transactional(readOnly = true)
    public TripInspectionResponse get(UUID actor, UUID bookingId, String stage) {
        TripInspection inspection = load(mapper.toBookingId(bookingId), mapper.toStage(stage));
        inspection.ensureVisibleTo(actor);
        return mapper.toResponse(inspection);
    }

    @Override
    public TripInspectionResponse open(UUID actor, UUID bookingId, String stage) {
        BookingId tripId = mapper.toBookingId(bookingId);
        InspectionStage inspectionStage = mapper.toStage(stage);
        RenterId renter = mapper.toRenterId(actor);
        Optional<TripInspection> existing = inspections.findByBookingIdAndStage(tripId, inspectionStage);
        if (existing.isPresent()) {
            existing.get().ensureVisibleTo(actor);
            return mapper.toResponse(existing.get());
        }
        Trip trip = trips.findById(tripId).orElseThrow(() -> new TripNotFoundException(tripId));
        Optional<TripInspection> checkIn = inspectionStage == InspectionStage.CHECK_OUT
                ? inspections.findByBookingIdAndStage(tripId, InspectionStage.CHECK_IN)
                : Optional.empty();
        TripInspection inspection = TripInspection.start(InspectionId.newId(), trip, inspectionStage, renter,
                today(), properties.sameDayReturn(), clock.instant(), checkIn);
        return mapper.toResponse(inspections.save(inspection));
    }

    @Override
    public TripInspectionResponse photograph(UUID actor, UUID bookingId, String stage, String slot,
                                             AttachPhotoRequest request) {
        TripInspection inspection = load(mapper.toBookingId(bookingId), mapper.toStage(stage));
        ImageId imageId = mapper.toImageId(request.imageId());
        inspection.photograph(mapper.toRenterId(actor), mapper.toSlot(slot), imageId,
                renterImages.findAllById(List.of(imageId)));
        return mapper.toResponse(inspections.save(inspection));
    }

    @Override
    public TripInspectionResponse recordDashboard(UUID actor, UUID bookingId, String stage,
                                                  RecordDashboardRequest request) {
        TripInspection inspection = load(mapper.toBookingId(bookingId), mapper.toStage(stage));
        ImageId imageId = mapper.toImageId(request.imageId());
        inspection.recordDashboard(mapper.toRenterId(actor), imageId, mapper.toReading(request),
                renterImages.findAllById(List.of(imageId)));
        return mapper.toResponse(inspections.save(inspection));
    }

    @Override
    public TripInspectionResponse markParkingSpot(UUID actor, UUID bookingId, String stage,
                                                  ParkingSpotRequest request) {
        TripInspection inspection = load(mapper.toBookingId(bookingId), mapper.toStage(stage));
        ImageId imageId = Objects.isNull(request.imageId()) ? null : mapper.toImageId(request.imageId());
        inspection.markParkingSpot(mapper.toRenterId(actor), mapper.toParkingSpot(request), imageId,
                Objects.isNull(imageId) ? List.of() : renterImages.findAllById(List.of(imageId)));
        return mapper.toResponse(inspections.save(inspection));
    }

    @Override
    public TripInspectionResponse reportDamage(UUID actor, UUID bookingId, String stage,
                                               ReportDamageRequest request) {
        TripInspection inspection = load(mapper.toBookingId(bookingId), mapper.toStage(stage));
        List<DamageNote> newDamages = mapper.toNotes(request.newDamages());
        List<ImageId> imageIds = newDamages.stream()
                .flatMap(damage -> Objects.requireNonNullElse(damage.imageIds(), List.<UUID>of()).stream())
                .map(ImageId::new)
                .toList();
        List<CarDamage> knownDamage = Objects.isNull(inspection.getListingId()) ? List.of()
                : carDamages.activeOf(inspection.getListingId());
        inspection.reportDamage(mapper.toRenterId(actor), request.damageFound(),
                mapper.toDamageIds(request.stillThereIds()), newDamages, knownDamage,
                renterImages.findAllById(imageIds));
        return mapper.toResponse(inspections.save(inspection));
    }

    @Override
    public TripInspectionResponse complete(UUID actor, UUID bookingId, String stage) {
        TripInspection inspection = load(mapper.toBookingId(bookingId), mapper.toStage(stage));
        inspection.complete(mapper.toRenterId(actor), clock.instant());
        return mapper.toResponse(inspections.save(inspection));
    }

    private TripInspection load(BookingId bookingId, InspectionStage stage) {
        return inspections.findByBookingIdAndStage(bookingId, stage)
                .orElseThrow(() -> new TripInspectionNotFoundException(bookingId, stage));
    }

    private LocalDate today() {
        return LocalDate.now(clock.withZone(properties.zone()));
    }
}
