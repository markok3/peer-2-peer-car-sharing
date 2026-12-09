package com.carsharing.inspections.domain.model;

import com.carsharing.inspections.domain.enums.InspectionStage;
import com.carsharing.inspections.domain.enums.InspectionStatus;
import com.carsharing.inspections.domain.enums.InspectionStep;
import com.carsharing.inspections.domain.enums.PhotoSlot;
import com.carsharing.inspections.events.TripInspectionCompleted;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.ForbiddenOperationException;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;
import org.hibernate.type.SqlTypes;

/**
 * Aggregate root: the renter's inspection of the car at pick-up ({@code CHECK_IN}) or at return ({@code CHECK_OUT}).
 * One per trip and stage.
 * <p>
 * Steps: the four sides of the car, the front seats, the back seats and the trunk, the dashboard with the odometer and fuel level, and damage
 * found (photos and an optional note) or none. At the check-out of a delivered trip (delivery v1) also where the renter
 * left the car ({@link #markParkingSpot}). The renter fills them in any order and may redo one until the
 * inspection is completed; then it is the record of the car's condition and never changes. The trip starts (ends)
 * only once its check-in (check-out) is completed: Booking asks before it starts or ends the trip.
 * <p>
 * Photos are Media images the renter uploaded; their URLs are filled in from Media's events. Also the persisted
 * model (table {@code inspections.trip_inspections}).
 */
@Entity
@Table(name = "trip_inspections", schema = "inspections")
@Audited
@AuditTable(value = "trip_inspections_aud", schema = "inspections")
@SQLDelete(sql = "UPDATE inspections.trip_inspections SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class TripInspection extends BaseAggregateRoot {

    public static final int MAX_DAMAGE_PHOTOS = 8;
    public static final int MAX_DAMAGE_DESCRIPTION = 500;
    public static final int MAX_NEW_DAMAGES = 8;

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private InspectionId id;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "booking_id"))
    private BookingId bookingId;

    @Enumerated(EnumType.STRING)
    private InspectionStage stage;

    /** The car. {@code null} only on inspections opened before the damage register. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "listing_id"))
    private ListingId listingId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "renter_id"))
    private RenterId renterId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "host_id"))
    private HostId hostId;

    @Enumerated(EnumType.STRING)
    private InspectionStatus status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "photos", columnDefinition = "jsonb")
    private List<InspectionPhoto> photos = new ArrayList<>();

    /** The odometer and fuel level read with the dashboard photo; {@code null} until that step is done. */
    @Embedded
    private DashboardReading dashboard;

    /** Check-out only: the odometer at pick-up, from the check-in. {@code null} when the trip had no check-in. */
    @Column(name = "odometer_at_pick_up_km")
    private Integer odometerAtPickUpKm;

    /** {@code null} until the renter answered the damage step. */
    private Boolean damageFound;

    /** Known damage of the car (its register) the renter confirmed is still there. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "still_there_damage_ids", columnDefinition = "jsonb")
    private List<UUID> stillThereDamageIds = new ArrayList<>();

    /** Damage the renter found that is not in the register yet; it enters it when the inspection is completed. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "new_damages", columnDefinition = "jsonb")
    private List<NewDamage> newDamages = new ArrayList<>();

    /**
     * Delivery v1: {@code ADDRESS} or {@code AIRPORT} when the host brought the car (then the check-out needs the
     * {@link #parkingSpot}, and at an airport its photo); {@code null} otherwise and on inspections from before.
     */
    private String tripDelivery;

    /** Check-out of a delivered trip: where the renter left the car; {@code null} until marked. */
    @Embedded
    private ParkingSpot parkingSpot;

    private Instant startedAt;

    private Instant completedAt;

    private TripInspection(InspectionId id, Trip trip, InspectionStage stage, Instant startedAt) {
        this.id = Guard.notNull(id, "id");
        this.bookingId = trip.getId();
        this.listingId = trip.getListingId();
        this.stage = Guard.notNull(stage, "stage");
        this.renterId = trip.getRenterId();
        this.hostId = trip.getHostId();
        this.tripDelivery = trip.getDelivery();
        this.status = InspectionStatus.IN_PROGRESS;
        this.startedAt = Guard.notNull(startedAt, "startedAt");
    }

    /**
     * The renter opens the check-in or check-out of their trip ({@link Trip#ensureInspectableBy}).
     *
     * @param sameDayReturn development setting: the check-out opens on the pick-up day ({@link Trip#checkOutFrom})
     * @param checkIn the trip's completed check-in, for a check-out (its odometer is the lowest the check-out
     *                may show); empty for a check-in, or a trip started before check-ins existed
     */
    public static TripInspection start(InspectionId id, Trip trip, InspectionStage stage, RenterId actor,
                                       LocalDate today, boolean sameDayReturn, Instant now,
                                       Optional<TripInspection> checkIn) {
        Guard.notNull(trip, "trip").ensureInspectableBy(actor, stage, today, sameDayReturn);
        TripInspection inspection = new TripInspection(id, trip, stage, now);
        if (stage == InspectionStage.CHECK_OUT) {
            inspection.odometerAtPickUpKm = checkIn
                    .filter(TripInspection::isCompleted)
                    .map(TripInspection::getDashboard)
                    .map(DashboardReading::odometerKm)
                    .orElse(null);
        }
        return inspection;
    }

    // --- Steps ----------------------------------------------------------------------------------------------------

    /** Steps "Exterior" and "Interior": the photo of one side of the car, its seats or its trunk, replacing an earlier one. */
    public void photograph(RenterId actor, PhotoSlot slot, ImageId imageId, Collection<RenterImage> knownImages) {
        ensureEditableBy(actor);
        Guard.notNull(slot, "slot");
        Guard.isTrue(InspectionStep.EXTERIOR.requiredSlots().contains(slot)
                        || InspectionStep.INTERIOR.requiredSlots().contains(slot),
                "the %s photo is taken in its own step".formatted(slot.label()));
        replacePhotos(slot, List.of(photoFor(slot, Guard.notNull(imageId, "imageId"), knownImages)));
    }

    /**
     * Step "Dashboard": the photo with the odometer and fuel level the renter reads from it. At check-out the odometer
     * cannot be lower than at pick-up.
     */
    public void recordDashboard(RenterId actor, ImageId imageId, DashboardReading reading,
                                Collection<RenterImage> knownImages) {
        ensureEditableBy(actor);
        Guard.notNull(reading, "reading");
        if (Objects.nonNull(odometerAtPickUpKm) && reading.odometerKm() < odometerAtPickUpKm) {
            throw new BusinessRuleViolationException(
                    "The odometer must show at least %,d km, the reading at pick-up".formatted(odometerAtPickUpKm));
        }
        InspectionPhoto photo = photoFor(PhotoSlot.DASHBOARD, Guard.notNull(imageId, "imageId"), knownImages);
        replacePhotos(PhotoSlot.DASHBOARD, List.of(photo));
        this.dashboard = reading;
    }

    /**
     * Step "Damage": none found, or damage: known damage of this car the renter confirms is still there and/or new
     * damage (each with 1 to {@value #MAX_DAMAGE_PHOTOS} of the renter's photos and an optional note of at most
     * {@value #MAX_DAMAGE_DESCRIPTION} characters). Replaces an earlier answer.
     *
     * @param knownDamage the car's active damage register, to check the confirmed ids against
     */
    public void reportDamage(RenterId actor, boolean found, List<CarDamageId> stillThere, List<DamageNote> newOnes,
                             Collection<CarDamage> knownDamage, Collection<RenterImage> knownImages) {
        ensureEditableBy(actor);
        List<CarDamageId> confirmed = List.copyOf(Objects.requireNonNullElse(stillThere, List.of()));
        List<DamageNote> added = List.copyOf(Objects.requireNonNullElse(newOnes, List.of()));
        if (!found) {
            Guard.isTrue(confirmed.isEmpty() && added.isEmpty(), "damage needs the answer \"I found damage\"");
            replacePhotos(PhotoSlot.DAMAGE, List.of());
            this.damageFound = false;
            this.stillThereDamageIds = List.of();
            this.newDamages = List.of();
            return;
        }
        Guard.isTrue(!confirmed.isEmpty() || !added.isEmpty(),
                "tick the known damage that is still there or add the new damage you found");
        Guard.isTrue(new HashSet<>(confirmed).size() == confirmed.size(), "a damage can be ticked only once");
        confirmed.forEach(damageId -> Guard.isTrue(knownDamage.stream().anyMatch(known -> known.getId()
                        .equals(damageId) && known.isActive() && Objects.nonNull(listingId) && known.isOf(listingId)),
                "damage %s is not known damage of this car".formatted(damageId)));
        Guard.isTrue(added.size() <= MAX_NEW_DAMAGES, "add at most " + MAX_NEW_DAMAGES + " new damages");
        List<NewDamage> damages = added.stream().map(this::validNewDamage).toList();
        List<ImageId> imageIds = damages.stream().flatMap(damage -> damage.imageIds().stream()).map(ImageId::new)
                .toList();
        Guard.isTrue(new HashSet<>(imageIds).size() == imageIds.size(), "a photo can be added only once");
        replacePhotos(PhotoSlot.DAMAGE, imageIds.stream()
                .map(imageId -> photoFor(PhotoSlot.DAMAGE, imageId, knownImages))
                .toList());
        this.damageFound = true;
        this.stillThereDamageIds = confirmed.stream().map(CarDamageId::value).toList();
        this.newDamages = damages;
    }

    /**
     * Delivery v1, check-out: where the renter left the car (a pin and an optional note), with a photo of the spot
     * (required when the car was handed over at an airport). Replaces an earlier answer.
     *
     * @param imageId {@code null} for no photo
     */
    public void markParkingSpot(RenterId actor, ParkingSpot spot, ImageId imageId,
                                Collection<RenterImage> knownImages) {
        ensureEditableBy(actor);
        if (stage != InspectionStage.CHECK_OUT) {
            throw new BusinessRuleViolationException("Where you left the car is marked at check-out");
        }
        Guard.notNull(spot, "parking spot");
        if (isAirportTrip() && Objects.isNull(imageId)) {
            throw new BusinessRuleViolationException("Add a photo of where you left the car at the airport");
        }
        replacePhotos(PhotoSlot.PARKING, Objects.isNull(imageId) ? List.of()
                : List.of(photoFor(PhotoSlot.PARKING, imageId, knownImages)));
        this.parkingSpot = spot;
    }

    /** The check-out of a car the host delivered asks where the renter left it. */
    public boolean needsParkingSpot() {
        return stage == InspectionStage.CHECK_OUT && Objects.nonNull(tripDelivery);
    }

    /** An airport return also needs a photo of where the car was left. */
    public boolean needsParkingPhoto() {
        return needsParkingSpot() && isAirportTrip();
    }

    private boolean isAirportTrip() {
        return "AIRPORT".equals(tripDelivery);
    }

    private NewDamage validNewDamage(DamageNote note) {
        List<UUID> ids = List.copyOf(Objects.requireNonNullElse(note.imageIds(), List.of()));
        Guard.isTrue(!ids.isEmpty(), "add at least one photo of each damage");
        Guard.isTrue(ids.size() <= MAX_DAMAGE_PHOTOS, "add at most " + MAX_DAMAGE_PHOTOS + " photos of a damage");
        String text = Objects.isNull(note.description()) || note.description().isBlank() ? null
                : note.description().strip();
        Guard.isTrue(Objects.isNull(text) || text.length() <= MAX_DAMAGE_DESCRIPTION,
                "describe the damage in at most " + MAX_DAMAGE_DESCRIPTION + " characters");
        return new NewDamage(CarDamageId.newId().value(), text, ids);
    }

    /**
     * The renter finishes the inspection; afterwards it never changes. Every step must be done. Completing a completed
     * inspection again changes nothing (the renter may retry starting the trip).
     */
    public void complete(RenterId actor, Instant now) {
        ensureRenter(actor);
        if (isCompleted()) {
            return;
        }
        List<String> missing = missing();
        if (!missing.isEmpty()) {
            throw new BusinessRuleViolationException("Still missing: " + String.join(", ", missing));
        }
        this.status = InspectionStatus.COMPLETED;
        this.completedAt = Guard.notNull(now, "now");
        registerEvent(TripInspectionCompleted.of(id.value(), bookingId.value(),
                Objects.isNull(listingId) ? null : listingId.value(), stage.name(), renterId.value(), hostId.value(),
                dashboard.odometerKm(), dashboard.fuelLevelEighths(), damageFound, photos.size(), newDamages.size(),
                stillThereDamageIds.size(), completedAt));
    }

    // --- Media ----------------------------------------------------------------------------------------------------

    /** Media processed (or reprocessed) a renter's image: the photo showing it gets its URLs. Idempotent. */
    public void imageProcessed(RenterImage image) {
        if (!image.uploadedBy(renterId)) {
            return;
        }
        this.photos = photos.stream()
                .map(photo -> photo.shows(image.getId()) && photo.specVersion() < image.getSpecVersion()
                        ? InspectionPhoto.of(photo.slot(), image) : photo)
                .toList();
    }

    /** Media rejected an image (not a picture, too large...): it is taken off the inspection, to be taken again. */
    public void imageRejected(ImageId imageId) {
        if (photos.stream().anyMatch(photo -> photo.shows(imageId) && !photo.processed())) {
            this.photos = photos.stream().filter(photo -> !photo.shows(imageId)).toList();
            this.newDamages = newDamages.stream()
                    .map(damage -> new NewDamage(damage.damageId(), damage.description(), damage.imageIds().stream()
                            .filter(id -> !id.equals(imageId.value())).toList()))
                    .filter(damage -> !damage.imageIds().isEmpty())
                    .toList();
        }
    }

    public boolean hasPhoto(ImageId imageId) {
        return photos.stream().anyMatch(photo -> photo.shows(imageId));
    }

    // --- Queries --------------------------------------------------------------------------------------------------

    public List<NewDamage> getNewDamages() {
        return List.copyOf(newDamages);
    }

    public List<UUID> getStillThereDamageIds() {
        return List.copyOf(stillThereDamageIds);
    }

    public boolean isCompleted() {
        return status == InspectionStatus.COMPLETED;
    }

    public List<InspectionPhoto> getPhotos() {
        return List.copyOf(photos);
    }

    /** The steps done so far, in flow order: where the wizard resumes. */
    public List<InspectionStep> completedSteps() {
        return Arrays.stream(InspectionStep.values()).filter(this::isDone).toList();
    }

    /** What is still missing before the inspection can be completed, as the renter is told ("back", "dashboard"). */
    public List<String> missing() {
        Stream<String> photosMissing = Stream.of(InspectionStep.EXTERIOR, InspectionStep.INTERIOR)
                .flatMap(step -> Arrays.stream(PhotoSlot.values())
                        .filter(slot -> step.requiredSlots().contains(slot) && !hasPhotoIn(slot))
                        .map(PhotoSlot::label));
        Stream<String> dashboardMissing = isDone(InspectionStep.DASHBOARD) ? Stream.empty()
                : Stream.of("dashboard photo with odometer and fuel level");
        Stream<String> damageMissing = isDone(InspectionStep.DAMAGE) ? Stream.empty() : Stream.of("damage report");
        Stream<String> parkingMissing = !needsParkingSpot() ? Stream.empty()
                : Objects.isNull(parkingSpot) ? Stream.of("where you left the car")
                : isAirportTrip() && !hasPhotoIn(PhotoSlot.PARKING) ? Stream.of(PhotoSlot.PARKING.label())
                : Stream.empty();
        return Stream.of(photosMissing, dashboardMissing, damageMissing, parkingMissing).flatMap(s -> s).toList();
    }

    public boolean involves(UUID accountId) {
        return renterId.value().equals(accountId) || hostId.value().equals(accountId);
    }

    /** Only the trip's renter and host see the inspection. */
    public void ensureVisibleTo(UUID accountId) {
        if (!involves(accountId)) {
            throw new ForbiddenOperationException("Only the renter or the host can see inspection " + id);
        }
    }

    // --- Internals ------------------------------------------------------------------------------------------------

    private boolean isDone(InspectionStep step) {
        return switch (step) {
            case EXTERIOR, INTERIOR -> step.requiredSlots().stream().allMatch(this::hasPhotoIn);
            case DASHBOARD -> Objects.nonNull(dashboard) && hasPhotoIn(PhotoSlot.DASHBOARD);
            case DAMAGE -> Objects.nonNull(damageFound)
                    && (!damageFound || !newDamages.isEmpty() || !stillThereDamageIds.isEmpty());
        };
    }

    private boolean hasPhotoIn(PhotoSlot slot) {
        return photos.stream().anyMatch(photo -> photo.in(slot));
    }

    private void replacePhotos(PhotoSlot slot, List<InspectionPhoto> newPhotos) {
        List<InspectionPhoto> others = photos.stream().filter(photo -> !photo.in(slot)).toList();
        newPhotos.forEach(photo -> Guard.isTrue(others.stream().noneMatch(other -> other.imageId()
                        .equals(photo.imageId())),
                "this photo is already used in another step"));
        this.photos = Stream.concat(others.stream(), newPhotos.stream()).toList();
    }

    private InspectionPhoto photoFor(PhotoSlot slot, ImageId imageId, Collection<RenterImage> knownImages) {
        Optional<RenterImage> known = knownImages.stream().filter(image -> image.getId().equals(imageId)).findFirst();
        if (known.isPresent() && !known.get().uploadedBy(renterId)) {
            throw new BusinessRuleViolationException("Photo %s was uploaded by someone else".formatted(imageId));
        }
        return known.map(image -> InspectionPhoto.of(slot, image)).orElseGet(() -> photos.stream()
                .filter(photo -> photo.shows(imageId))
                .findFirst()
                .map(photo -> new InspectionPhoto(slot, photo.imageId(), photo.specVersion(), photo.urls()))
                .orElseGet(() -> InspectionPhoto.processing(slot, imageId)));
    }

    private void ensureEditableBy(RenterId actor) {
        ensureRenter(actor);
        if (isCompleted()) {
            throw new BusinessRuleViolationException("This inspection is complete and can no longer be changed");
        }
    }

    private void ensureRenter(RenterId actor) {
        if (!renterId.equals(actor)) {
            throw new ForbiddenOperationException("Only the renter inspects the car of trip " + bookingId);
        }
    }
}
