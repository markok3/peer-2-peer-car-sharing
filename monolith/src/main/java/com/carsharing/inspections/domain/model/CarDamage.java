package com.carsharing.inspections.domain.model;

import com.carsharing.inspections.domain.enums.CarDamageStatus;
import com.carsharing.inspections.domain.enums.InspectionStage;
import com.carsharing.inspections.events.CarDamageRepaired;
import com.carsharing.inspections.events.CarDamageReported;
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
import java.util.List;
import java.util.Objects;
import java.util.UUID;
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
 * Aggregate root: one damage in a car's damage register. A renter reported it in a completed inspection; later
 * renters see it as known damage and confirm it is still there; the car's host marks it repaired.
 * <p>
 * Never deleted: a repaired damage keeps its row with status {@code REPAIRED} (and every version in
 * {@code car_damages_aud}). Also the persisted model (table {@code inspections.car_damages}).
 */
@Entity
@Table(name = "car_damages", schema = "inspections")
@Audited
@AuditTable(value = "car_damages_aud", schema = "inspections")
@SQLDelete(sql = "UPDATE inspections.car_damages SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class CarDamage extends BaseAggregateRoot {

    public static final int MAX_REPAIR_NOTE = 500;

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private CarDamageId id;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "listing_id"))
    private ListingId listingId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "host_id"))
    private HostId hostId;

    /** The renter who reported it. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "reported_by"))
    private RenterId reportedBy;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "reported_in_inspection_id"))
    private InspectionId reportedInInspection;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "booking_id"))
    private BookingId bookingId;

    /** At pick-up or at return. */
    @Enumerated(EnumType.STRING)
    private InspectionStage reportedAtStage;

    private String description;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "photos", columnDefinition = "jsonb")
    private List<DamagePhoto> photos;

    private Instant reportedAt;

    @Enumerated(EnumType.STRING)
    private CarDamageStatus status;

    /** How often later renters confirmed it is still there, and when last. */
    private int timesSeenAgain;

    private Instant lastSeenAt;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "last_seen_inspection_id"))
    private InspectionId lastSeenInInspection;

    private Instant repairedAt;

    private String repairNote;

    private CarDamage(CarDamageId id, TripInspection inspection, NewDamage damage) {
        this.id = Guard.notNull(id, "id");
        this.listingId = Guard.notNull(inspection.getListingId(), "listingId");
        this.hostId = inspection.getHostId();
        this.reportedBy = inspection.getRenterId();
        this.reportedInInspection = inspection.getId();
        this.bookingId = inspection.getBookingId();
        this.reportedAtStage = inspection.getStage();
        this.description = damage.description();
        this.photos = inspection.getPhotos().stream()
                .filter(photo -> damage.shows(photo.imageId()))
                .map(DamagePhoto::of)
                .toList();
        this.reportedAt = Guard.notNull(inspection.getCompletedAt(), "completedAt");
        this.status = CarDamageStatus.ACTIVE;
        this.lastSeenAt = reportedAt;
    }

    /** A new damage of a completed inspection enters the car's register, with the id it got in the inspection. */
    public static CarDamage reported(TripInspection inspection, NewDamage damage) {
        Guard.isTrue(inspection.isCompleted(), "only a completed inspection adds damage to the register");
        Guard.isTrue(inspection.getNewDamages().contains(damage), "the damage must belong to the inspection");
        CarDamage carDamage = new CarDamage(new CarDamageId(damage.damageId()), inspection, damage);
        carDamage.registerEvent(CarDamageReported.of(damage.damageId(), carDamage.listingId.value(),
                carDamage.hostId.value(), carDamage.reportedBy.value(), carDamage.bookingId.value(),
                carDamage.reportedAtStage.name(), carDamage.description, carDamage.photos.size(),
                carDamage.reportedAt));
        return carDamage;
    }

    public boolean isActive() {
        return status == CarDamageStatus.ACTIVE;
    }

    public boolean isOf(ListingId car) {
        return listingId.equals(car);
    }

    /**
     * A later renter confirmed in a completed inspection that the damage is still there. Counted once per inspection;
     * ignored once repaired (the host fixed it in the meantime).
     */
    public void seenAgain(InspectionId inspection, Instant at) {
        if (!isActive() || inspection.equals(lastSeenInInspection) || inspection.equals(reportedInInspection)) {
            return;
        }
        this.timesSeenAgain++;
        this.lastSeenInInspection = inspection;
        this.lastSeenAt = Guard.notNull(at, "at");
    }

    /**
     * The car's host fixed it, with an optional note. The damage stays in the register as repaired; it is no longer
     * known damage. Only the car's host may: the register belongs to their car.
     */
    public void markRepaired(HostId actor, String note, Instant now) {
        ensureOwnedBy(actor);
        if (!isActive()) {
            throw new BusinessRuleViolationException("This damage is already marked as repaired");
        }
        String cleanNote = Objects.isNull(note) || note.isBlank() ? null : note.strip();
        Guard.isTrue(Objects.isNull(cleanNote) || cleanNote.length() <= MAX_REPAIR_NOTE,
                "keep the note under " + MAX_REPAIR_NOTE + " characters");
        this.status = CarDamageStatus.REPAIRED;
        this.repairedAt = Guard.notNull(now, "now");
        this.repairNote = cleanNote;
        registerEvent(CarDamageRepaired.of(id.value(), listingId.value(), hostId.value(), repairedAt));
    }

    public void ensureOwnedBy(HostId actor) {
        if (!hostId.equals(actor)) {
            throw new ForbiddenOperationException("Only the host of the car can change damage " + id);
        }
    }

    public List<DamagePhoto> getPhotos() {
        return List.copyOf(photos);
    }

    // --- Media ----------------------------------------------------------------------------------------------------

    /** Media processed (or reprocessed) one of the reporter's images: the photo showing it gets its URLs. */
    public void imageProcessed(RenterImage image) {
        if (!image.uploadedBy(reportedBy)) {
            return;
        }
        this.photos = photos.stream()
                .map(photo -> photo.shows(image.getId()) && photo.specVersion() < image.getSpecVersion()
                        ? DamagePhoto.of(image) : photo)
                .toList();
    }

    /** Media rejected one of its images: the photo is dropped. */
    public void imageRejected(ImageId imageId) {
        this.photos = photos.stream().filter(photo -> !photo.shows(imageId) || photo.processed()).toList();
    }

    public boolean hasPhoto(ImageId imageId) {
        return photos.stream().anyMatch(photo -> photo.shows(imageId));
    }

    public UUID idValue() {
        return id.value();
    }
}
