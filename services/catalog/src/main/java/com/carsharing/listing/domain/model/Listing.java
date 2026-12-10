package com.carsharing.listing.domain.model;

import com.carsharing.listing.domain.enums.Airport;
import com.carsharing.listing.domain.enums.CarUsage;
import com.carsharing.listing.domain.enums.Feature;
import com.carsharing.listing.domain.enums.ListingRemovalReason;
import com.carsharing.listing.domain.enums.ListingStatus;
import com.carsharing.listing.domain.enums.ListingStep;
import com.carsharing.listing.domain.enums.MonthlySharingTarget;
import com.carsharing.listing.domain.enums.OdometerRange;
import com.carsharing.listing.domain.enums.SharingGoal;
import com.carsharing.listing.domain.exception.ListingNotFoundException;
import com.carsharing.listing.domain.exception.NotAHostException;
import com.carsharing.listing.events.AirportDeliveryOption;
import com.carsharing.listing.events.CarListed;
import com.carsharing.listing.events.DeliveryOptions;
import com.carsharing.listing.events.ListingDeliveryChanged;
import com.carsharing.listing.events.ListingMileageChanged;
import com.carsharing.listing.events.ListingSecurityDepositChanged;
import com.carsharing.listing.events.ListingBookingTermsChanged;
import com.carsharing.listing.events.ListingDelisted;
import com.carsharing.listing.events.ListingPaused;
import com.carsharing.listing.events.ListingPriceChanged;
import com.carsharing.listing.events.ListingRemoved;
import com.carsharing.listing.events.ListingRestored;
import com.carsharing.listing.events.ListingSummaryChanged;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.ForbiddenOperationException;
import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.Money;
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
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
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
 * Aggregate root: a host's offer to rent out one car, from the first step of listing it to delisting.
 * <p>
 * Lifecycle: a host {@link #start starts} a listing ({@code IN_PROGRESS}) and fills it in step by step
 * ({@link ListingStep}); every step is saved, so the host can stop and resume at {@link #nextStep()}. Publishing
 * checks that the required steps are done and the photos are the host's own ready images; the listing goes
 * {@code ACTIVE} when the host account is already active, otherwise {@code SUBMITTED} until Hosts reports
 * {@code HostActivated}. An active listing can be {@code PAUSED} and resumed, or {@code DELISTED} and relisted.
 * <p>
 * Rules: only the owning host changes it; the car is at most {@value #MAX_CAR_AGE_YEARS} years old, has a clean
 * title and fewer than 200,000 km; the daily price is above zero; only ACTIVE listings appear in search and can be
 * booked.
 * <p>
 * Also the persisted model (table {@code listing.listings}). While a listing is in progress the value objects of
 * the steps not done yet are {@code null}.
 */
@Entity
@Table(name = "listings", schema = "listing")
@Audited
@AuditTable(value = "listings_aud", schema = "listing")
@SQLDelete(sql = "UPDATE listing.listings SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class Listing extends BaseAggregateRoot {

    public static final int MAX_PHOTOS = 20;
    public static final int MIN_PHOTOS = 1;
    public static final int MAX_CAR_AGE_YEARS = 20;
    /** Longest note to the host when our team restores a removed listing. */
    public static final int MAX_RESTORATION_NOTE = 1000;
    public static final int MAX_DESCRIPTION_LENGTH = 2000;
    /** Security deposit v1: the smallest and largest deposit a host may ask for, in whole units of the currency. */
    public static final int MIN_SECURITY_DEPOSIT = 50;
    public static final int MAX_SECURITY_DEPOSIT = 3000;

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private ListingId id;

    /** The owning host account, referenced by id only. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "host_id"))
    private HostId hostId;

    // --- Step CAR -----------------------------------------------------------------------------------------------

    @Embedded
    private Car car;

    @Embedded
    private CarCondition condition;

    @Embedded
    private Location location;

    // --- Steps GOALS and MONTHLY_TRIPS (optional) ---------------------------------------------------------------

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "sharing_goals", columnDefinition = "jsonb")
    private Set<SharingGoal> sharingGoals;

    @Enumerated(EnumType.STRING)
    private CarUsage carUsage;

    @Enumerated(EnumType.STRING)
    private MonthlySharingTarget monthlySharingTarget;

    // --- Step AVAILABILITY --------------------------------------------------------------------------------------

    @Embedded
    private Availability availability;

    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "daily_price_amount"))
    @AttributeOverride(name = "currency", column = @Column(name = "daily_price_currency"))
    private Money dailyPrice;

    @Embedded
    @AttributeOverride(name = "extraKmFee.amount", column = @Column(name = "extra_km_fee_amount"))
    @AttributeOverride(name = "extraKmFee.currency", column = @Column(name = "extra_km_fee_currency"))
    private RentalTerms rentalTerms;

    // --- Delivery (delivery v1, optional, after the car is listed) -------------------------------------------------

    /** Delivery to the renter's address; {@code null} when the host does not deliver to addresses. */
    @Embedded
    @AttributeOverride(name = "radiusKm", column = @Column(name = "delivery_radius_km"))
    @AttributeOverride(name = "baseFee.amount", column = @Column(name = "delivery_base_fee_amount"))
    @AttributeOverride(name = "baseFee.currency", column = @Column(name = "delivery_base_fee_currency"))
    @AttributeOverride(name = "feePerKm.amount", column = @Column(name = "delivery_fee_per_km_amount"))
    @AttributeOverride(name = "feePerKm.currency", column = @Column(name = "delivery_fee_per_km_currency"))
    @AttributeOverride(name = "freeFromDays", column = @Column(name = "delivery_free_from_days"))
    private DeliveryOffer delivery;

    /** Airports the host hands the car over at, one entry per airport; {@code null} on listings from before. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "airport_deliveries", columnDefinition = "jsonb")
    private List<AirportDelivery> airportDeliveries;

    /**
     * Search key: the codes of {@link #airportDeliveries} between commas (",SKP,OHD,"), so search can find the cars
     * that deliver to an airport without reading JSON. {@code null} when none.
     */
    @Getter(AccessLevel.NONE)
    @Column(name = "delivery_airport_codes")
    private String deliveryAirportCodes;

    // --- Security deposit (security deposit v1, optional) ----------------------------------------------------------

    /** What renters leave on their card while they have the car; {@code null} when the host asks for none. */
    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "security_deposit_amount"))
    @AttributeOverride(name = "currency", column = @Column(name = "security_deposit_currency"))
    private Money securityDeposit;

    // --- Step VEHICLE_DETAILS -----------------------------------------------------------------------------------

    @Embedded
    private CarSpecs specs;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "features", columnDefinition = "jsonb")
    private Set<Feature> features;

    private String description;

    // --- Step PHOTOS ----------------------------------------------------------------------------------------------

    /** Media images with their permanent URLs, in display order; the first is the cover photo. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "photos", columnDefinition = "jsonb")
    private List<CarPhoto> photos;

    // --- Step SAFETY_STANDARDS ------------------------------------------------------------------------------------

    @Embedded
    @AttributeOverride(name = "version", column = @Column(name = "safety_standards_version"))
    @AttributeOverride(name = "acknowledgedOn", column = @Column(name = "safety_standards_acknowledged_on"))
    private SafetyStandardsAcknowledgement safetyStandards;

    // --- Progress and lifecycle -----------------------------------------------------------------------------------

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "completed_steps", columnDefinition = "jsonb")
    private Set<ListingStep> completedSteps;

    @Enumerated(EnumType.STRING)
    private ListingStatus status;

    /** Set while our team has removed the listing (support v6); all {@code removal_*} columns NULL otherwise. */
    @Embedded
    @AttributeOverride(name = "reason", column = @Column(name = "removal_reason"))
    @AttributeOverride(name = "statement", column = @Column(name = "removal_statement"))
    @AttributeOverride(name = "removedBy", column = @Column(name = "removal_by"))
    @AttributeOverride(name = "removedAt", column = @Column(name = "removal_at"))
    @AttributeOverride(name = "statusBefore", column = @Column(name = "removal_status_before"))
    private ListingRemoval removal;

    private Listing(ListingId id, HostId hostId) {
        this.id = Guard.notNull(id, "id");
        this.hostId = Guard.notNull(hostId, "hostId");
        this.rentalTerms = RentalTerms.standard();
        this.sharingGoals = EnumSet.noneOf(SharingGoal.class);
        this.features = EnumSet.noneOf(Feature.class);
        this.photos = List.of();
        this.completedSteps = EnumSet.noneOf(ListingStep.class);
        this.airportDeliveries = List.of();
        this.status = ListingStatus.IN_PROGRESS;
    }

    /**
     * A host starts listing a car. Hosts who are still onboarding may start (their host steps are part of the same
     * flow); a host that Listing knows as suspended or closed may not.
     *
     * @param knownHost Listing's view of the host, empty when the host account has not been activated yet
     */
    public static Listing start(HostId hostId, Optional<Host> knownHost) {
        knownHost.ifPresent(Host::ensureCanList);
        return new Listing(ListingId.newId(), hostId);
    }

    /**
     * Creates a listing in one go, without the step-by-step flow (API clients and demo data, {@code POST /listings}).
     * Only an active host may; the optional steps and the safety standards are left open. The photos are Media images,
     * with the same rules as the step "Car photos" ({@link #arrangePhotos}); afterwards the listing changes through the
     * same step methods as one started in the wizard.
     *
     * @param knownImages Listing's copies of the given images that Media has already processed
     */
    public static Listing draft(Host host, Car car, CarSpecs specs, Set<Feature> features, RentalTerms rentalTerms,
                                Location location, Money dailyPrice, List<ImageId> photoIds,
                                Collection<HostImage> knownImages, int currentYear) {
        host.ensureCanList();
        Listing listing = new Listing(ListingId.newId(), host.getId());
        listing.ensureEligible(Guard.notNull(car, "car"), null, currentYear);
        listing.car = car;
        listing.location = Guard.notNull(location, "location");
        listing.complete(ListingStep.CAR);
        listing.availability = Availability.standard();
        listing.dailyPrice = validPrice(dailyPrice);
        listing.rentalTerms = Guard.notNull(rentalTerms, "rentalTerms");
        listing.complete(ListingStep.AVAILABILITY);
        listing.specs = Guard.notNull(specs, "specs");
        listing.features = copyOf(features);
        listing.complete(ListingStep.VEHICLE_DETAILS);
        listing.arrangePhotos(photoIds, knownImages);
        return listing;
    }

    public void ensureOwnedBy(HostId actor) {
        if (!hostId.equals(actor)) {
            throw new ForbiddenOperationException("Only the host who owns listing %s can change it".formatted(id));
        }
    }

    // --- Steps ----------------------------------------------------------------------------------------------------

    /**
     * Step "Your car". The car must be at most {@value #MAX_CAR_AGE_YEARS} years old, have a clean title and fewer
     * than 200,000 km.
     */
    public void describeCar(Car newCar, CarCondition newCondition, Location newLocation, int currentYear) {
        Guard.notNull(newCar, "car");
        Guard.notNull(newCondition, "condition");
        ensureEligible(newCar, newCondition, currentYear);
        Summary before = summary();
        this.car = newCar;
        this.condition = newCondition;
        this.location = Guard.notNull(newLocation, "location");
        complete(ListingStep.CAR);
        publishSummaryChangeSince(before);
    }

    /** Step "Your goals" (optional). */
    public void setGoals(Set<SharingGoal> goals, CarUsage usage) {
        Guard.isTrue(Objects.nonNull(goals) && !goals.isEmpty(), "choose at least one goal");
        this.sharingGoals = EnumSet.copyOf(goals);
        this.carUsage = Guard.notNull(usage, "carUsage");
        complete(ListingStep.GOALS);
    }

    /** Step "Monthly trips" (optional). */
    public void setMonthlySharingTarget(MonthlySharingTarget target) {
        this.monthlySharingTarget = Guard.notNull(target, "monthlySharingTarget");
        complete(ListingStep.MONTHLY_TRIPS);
    }

    /** Step "Car availability": notice, trip lengths and the daily price. */
    public void setAvailability(Availability newAvailability, Money newDailyPrice) {
        setAvailability(newAvailability, newDailyPrice, null);
    }

    /**
     * Step "Car availability" with the car's mileage (extra mileage v1): {@code mileage} {@code null} keeps it as it
     * is; otherwise its limit and fee replace the car's ({@link #changeMileage}).
     */
    public void setAvailability(Availability newAvailability, Money newDailyPrice, Mileage mileage) {
        Availability before = availability;
        this.availability = Guard.notNull(newAvailability, "availability");
        changeDailyPrice(newDailyPrice);
        if (Objects.nonNull(mileage)) {
            changeMileage(mileage);
        }
        complete(ListingStep.AVAILABILITY);
        if (status == ListingStatus.ACTIVE && !availability.equals(before)) {
            registerEvent(ListingBookingTermsChanged.of(id.value(), availability.bookingMode().name(),
                    availability.advanceNotice().duration().toHours(), availability.minTripDays(),
                    availability.maxTripDays()));
        }
    }

    /** Step "Vehicle details". */
    public void describeVehicle(CarSpecs newSpecs, Set<Feature> newFeatures, String newDescription) {
        this.specs = Guard.notNull(newSpecs, "specs");
        this.features = copyOf(newFeatures);
        this.description = validDescription(newDescription);
        complete(ListingStep.VEHICLE_DETAILS);
    }

    /**
     * Step "Car photos": Media images in display order, cover photo first. An image Listing already knows as
     * processed must be this host's; one it does not know yet is kept as processing and filled in by
     * {@link #imageProcessed} when Media's event arrives. A listing that is live keeps at least {@value #MIN_PHOTOS}
     * photo and only processed ones.
     *
     * @param knownImages Listing's copies of the given images that Media has already processed
     */
    public void arrangePhotos(List<ImageId> imageIds, Collection<HostImage> knownImages) {
        List<ImageId> ids = List.copyOf(Objects.requireNonNullElse(imageIds, List.of()));
        Guard.isTrue(ids.size() <= MAX_PHOTOS, "a listing can have at most " + MAX_PHOTOS + " photos");
        Guard.isTrue(new HashSet<>(ids).size() == ids.size(), "a photo can be added only once");
        List<CarPhoto> arranged = ids.stream().map(imageId -> photoFor(imageId, knownImages)).toList();
        Summary before = summary();
        if (isLive()) {
            Guard.isTrue(arranged.size() >= MIN_PHOTOS,
                    "a published listing needs at least " + MIN_PHOTOS + " photo");
            Guard.isTrue(arranged.stream().allMatch(CarPhoto::processed),
                    "a published listing can only show photos that finished processing");
        }
        this.photos = arranged;
        markPhotosStep();
        publishSummaryChangeSince(before);
    }

    /**
     * Media processed (or reprocessed) an image of this listing's host: the photo showing it gets its URLs.
     * Idempotent; an older processing version is ignored.
     */
    public void imageProcessed(HostImage image) {
        if (!image.uploadedBy(hostId)) {
            return;
        }
        Summary before = summary();
        this.photos = photos.stream()
                .map(photo -> photo.shows(image.getId()) && photo.specVersion() < image.getSpecVersion()
                        ? CarPhoto.of(image) : photo)
                .toList();
        publishSummaryChangeSince(before);
    }

    /** Media rejected an image (not a picture, too large...): it is taken off the listing's photos. */
    public void imageRejected(ImageId imageId) {
        if (photos.stream().anyMatch(photo -> photo.shows(imageId) && !photo.processed())) {
            Summary before = summary();
            this.photos = photos.stream().filter(photo -> !photo.shows(imageId)).toList();
            markPhotosStep();
            publishSummaryChangeSince(before);
        }
    }

    public boolean hasPhoto(ImageId imageId) {
        return photos.stream().anyMatch(photo -> photo.shows(imageId));
    }

    /** Step "Safety & quality standards". */
    public void acknowledgeSafetyStandards(String version, LocalDate today) {
        this.safetyStandards = SafetyStandardsAcknowledgement.acknowledge(version, today);
        complete(ListingStep.SAFETY_STANDARDS);
    }

    /** The first step, in flow order, that is not done yet; empty when every step is done. */
    public Optional<ListingStep> nextStep() {
        return Arrays.stream(ListingStep.values()).filter(step -> !completedSteps.contains(step)).findFirst();
    }

    public Set<ListingStep> getCompletedSteps() {
        return Set.copyOf(completedSteps);
    }

    // --- Lifecycle ------------------------------------------------------------------------------------------------

    /**
     * Step "Submit your listing", and relisting a delisted car.
     * <p>
     * A listing in progress needs every required step done, the current safety standards acknowledged and all its
     * photos processed by Media. It goes live at once when the host account is active, and otherwise waits as
     * {@code SUBMITTED} for {@link #hostActivated(Host)}.
     *
     * @param knownHost Listing's view of the host; empty while the host account has not been activated
     */
    public void publish(Optional<Host> knownHost) {
        switch (status) {
            case IN_PROGRESS -> submit(knownHost);
            case DELISTED -> goLive(knownHost.orElseThrow(() -> new NotAHostException(hostId)));
            // Submitted before Listing heard of the activation: publishing again once the host is known to be active
            // (HostActivated processed) puts it live, so a client can retry instead of waiting for the event.
            case SUBMITTED -> goLive(knownHost.filter(Host::isActive).orElseThrow(() -> new BusinessRuleViolationException(
                    "Listing %s is submitted; it goes live once the host account is activated".formatted(id))));
            case ACTIVE -> throw new BusinessRuleViolationException("Listing %s is already active".formatted(id));
            case PAUSED -> throw new BusinessRuleViolationException(
                    "Listing %s is paused; resume it instead".formatted(id));
            case REMOVED -> throw removedByStaff();
        }
    }

    // --- Removal by our team (support v6) ---------------------------------------------------------------------------

    /**
     * Our team takes the listing off the platform, whatever its status, with a statement of reasons for the host. A car
     * on the market is delisted for everyone who copied it ({@code ListingDelisted}: Booking closes its calendar,
     * Favourites shows it as not available), and Booking cancels its upcoming confirmed trips on {@code ListingRemoved}
     * with everything back to the renters (car removal v1). Not while the car is out on a trip: the trip ends first.
     * Only staff restore it.
     *
     * @param carOnTrip whether a renter has the car right now (asked through {@link com.carsharing.listing.TripsUnderWay})
     */
    public void removeByStaff(ListingRemovalReason reason, String statement, UUID staffId, Instant now,
                              boolean carOnTrip) {
        if (status == ListingStatus.REMOVED) {
            throw new BusinessRuleViolationException("This listing is already removed");
        }
        if (carOnTrip) {
            throw new BusinessRuleViolationException(
                    "This car is out on a trip right now. Remove it once the renter has returned it");
        }
        ListingRemoval newRemoval = new ListingRemoval(reason, statement, staffId, now, status);
        boolean onTheMarket = status == ListingStatus.ACTIVE || status == ListingStatus.PAUSED;
        this.removal = newRemoval;
        this.status = ListingStatus.REMOVED;
        if (onTheMarket) {
            registerEvent(ListingDelisted.of(id.value(), ListingDelisted.BY_STAFF));
        }
        registerEvent(ListingRemoved.of(id.value(), hostId.value(), carName(), reason.name(),
                newRemoval.statement(), staffId));
    }

    /**
     * Our team lifts the removal. A listing that was on the market comes back paused, so the host decides when it is
     * bookable again (resume); one still being written or waiting for the host's activation goes back to that.
     */
    public void restoreByStaff(UUID staffId, String note) {
        if (status != ListingStatus.REMOVED || Objects.isNull(removal)) {
            throw new BusinessRuleViolationException("Only a removed listing can be restored");
        }
        if (Objects.nonNull(note) && note.strip().length() > MAX_RESTORATION_NOTE) {
            throw new BusinessRuleViolationException(
                    "The note to the host is at most %d characters".formatted(MAX_RESTORATION_NOTE));
        }
        ListingStatus before = removal.statusBefore();
        this.status = before == ListingStatus.IN_PROGRESS || before == ListingStatus.SUBMITTED
                || before == ListingStatus.DELISTED ? before : ListingStatus.PAUSED;
        this.removal = null;
        registerEvent(ListingRestored.of(id.value(), hostId.value(), carName(), staffId,
                Objects.isNull(note) || note.isBlank() ? null : note.strip()));
    }

    public boolean isRemoved() {
        return status == ListingStatus.REMOVED;
    }

    private BusinessRuleViolationException removedByStaff() {
        return new BusinessRuleViolationException(
                "Our team removed this listing; contact support to have it restored");
    }

    /** The host account was activated: a submitted listing goes live. Idempotent. */
    public void hostActivated(Host host) {
        if (status == ListingStatus.SUBMITTED && host.getId().equals(hostId) && host.isActive()) {
            goLive(host);
        }
    }

    /** The host snoozes an active listing: hidden from search, no new bookings. */
    public void pause() {
        if (status != ListingStatus.ACTIVE) {
            throw new BusinessRuleViolationException("Only an active listing can be paused");
        }
        this.status = ListingStatus.PAUSED;
        registerEvent(ListingPaused.of(id.value()));
    }

    /** A paused listing becomes active again, if the host may still list cars. */
    public void resume(Host owner) {
        if (status == ListingStatus.REMOVED) {
            throw removedByStaff();
        }
        if (status != ListingStatus.PAUSED) {
            throw new BusinessRuleViolationException("Only a paused listing can be resumed");
        }
        goLive(owner);
    }

    /**
     * The host takes the car off the market. Not while the car is out on a trip: the renter returns it first. Booking
     * then cancels the car's upcoming confirmed trips as the host's cancellations, everything back to the renters
     * ({@code ListingDelisted} with cause {@code HOST}, car removal v1).
     *
     * @param carOnTrip whether a renter has the car right now (asked through {@link com.carsharing.listing.TripsUnderWay})
     */
    public void delist(boolean carOnTrip) {
        if (status != ListingStatus.ACTIVE && status != ListingStatus.PAUSED) {
            throw new BusinessRuleViolationException("Only an active or paused listing can be delisted");
        }
        if (carOnTrip) {
            throw new BusinessRuleViolationException(
                    "This car is out on a trip right now. You can delist it once the renter has returned it");
        }
        takeOffMarket(ListingDelisted.BY_HOST);
    }

    /**
     * The owning host account was deactivated: an active or paused listing is delisted, anything else stays as it
     * is. Its trips are left to the account's own events (a termination cancels them, a suspension doesn't). Idempotent,
     * so a repeated event changes nothing.
     */
    public void delistBecauseHostLeft() {
        if (status == ListingStatus.ACTIVE || status == ListingStatus.PAUSED) {
            takeOffMarket(ListingDelisted.HOST_ACCOUNT_ENDED);
        }
    }

    private void takeOffMarket(String cause) {
        this.status = ListingStatus.DELISTED;
        registerEvent(ListingDelisted.of(id.value(), cause));
    }

    public boolean isActive() {
        return status == ListingStatus.ACTIVE;
    }

    /**
     * Only an active listing is public. Any other status is "not found" for everyone but the owner, so a paused,
     * submitted or delisted car does not leak through its id.
     */
    public void ensurePubliclyVisible() {
        if (!isActive()) {
            throw new ListingNotFoundException(id);
        }
    }

    // --- Price ----------------------------------------------------------------------------------------------------

    public void changeDailyPrice(Money newPrice) {
        Money price = validPrice(newPrice);
        if (price.equals(dailyPrice)) {
            return;
        }
        this.dailyPrice = price;
        if (status == ListingStatus.ACTIVE) {
            registerEvent(ListingPriceChanged.of(id.value(), price));
        }
    }

    // --- Security deposit -----------------------------------------------------------------------------------------

    /**
     * The host asks renters for a security deposit (security deposit v1): a whole amount from
     * {@link #MIN_SECURITY_DEPOSIT} to {@link #MAX_SECURITY_DEPOSIT} in the car's currency, or {@code null} for none.
     * An active car tells Booking ({@link ListingSecurityDepositChanged}); trips already booked keep theirs.
     */
    public void changeSecurityDeposit(Money deposit) {
        if (Objects.nonNull(deposit)) {
            Guard.isTrue(deposit.amount().stripTrailingZeros().scale() <= 0,
                    "the security deposit must be a whole amount");
            Guard.isTrue(deposit.amount().intValue() >= MIN_SECURITY_DEPOSIT
                            && deposit.amount().intValue() <= MAX_SECURITY_DEPOSIT,
                    "the security deposit must be from %d to %d".formatted(MIN_SECURITY_DEPOSIT,
                            MAX_SECURITY_DEPOSIT));
            Guard.isTrue(Objects.isNull(dailyPrice) || dailyPrice.currency().equals(deposit.currency()),
                    "the security deposit must be in the car's currency");
        }
        if (Objects.equals(deposit, securityDeposit)) {
            return;
        }
        this.securityDeposit = deposit;
        if (status == ListingStatus.ACTIVE) {
            registerEvent(ListingSecurityDepositChanged.of(id.value(), deposit));
        }
    }

    // --- Mileage (extra mileage v1) --------------------------------------------------------------------------------

    /**
     * The host sets how far renters may drive: unlimited, or a daily limit in kilometres with a fee for each
     * kilometre over the trip's allowance (rules in
     * {@link RentalTerms}), in the car's currency. An active car tells Booking ({@link ListingMileageChanged}); trips
     * already booked keep the mileage they were booked with.
     */
    public void changeMileage(Mileage mileage) {
        Guard.notNull(mileage, "mileage");
        Integer dailyLimit = mileage.dailyLimit();
        Money extraKmFee = mileage.extraKmFee();
        if (Objects.nonNull(extraKmFee)) {
            Guard.isTrue(Objects.isNull(dailyPrice) || dailyPrice.currency().equals(extraKmFee.currency()),
                    "the fee per extra km must be in the car's currency");
        }
        this.rentalTerms = rentalTerms.withMileage(dailyLimit, extraKmFee);
        // Sent on every save of an active car, changed or not: Booking learns the terms of cars listed before extra
        // mileage v1 (their CarListed had none) once the host saves them; its copy is set, so repeats change nothing.
        if (status == ListingStatus.ACTIVE) {
            registerEvent(ListingMileageChanged.of(id.value(), dailyLimit, extraKmFee));
        }
    }

    // --- Delivery -------------------------------------------------------------------------------------------------

    /**
     * The host sets how they deliver the car (delivery v1): to addresses within a radius ({@code addressDelivery},
     * {@code null} for not at all) and at airports (one entry per airport, empty for none). Replaces what was set
     * before. Fees are in the car's currency; address delivery needs the car's pick-up spot (step CAR), since the
     * radius is measured from it. An active car tells Booking ({@link ListingDeliveryChanged}).
     */
    public void changeDelivery(DeliveryOffer addressDelivery, List<AirportDelivery> airports) {
        List<AirportDelivery> newAirports = List.copyOf(Objects.requireNonNullElse(airports, List.of()));
        Guard.isTrue(newAirports.stream().map(AirportDelivery::airport).distinct().count() == newAirports.size(),
                "each airport can be added only once");
        if (Objects.nonNull(addressDelivery)) {
            Guard.isTrue(Objects.nonNull(location), "add the car's pick-up spot before offering delivery");
            ensureCarCurrency(addressDelivery.currency());
        }
        newAirports.forEach(airport -> ensureCarCurrency(airport.feeCurrency()));
        DeliveryOptions before = deliveryOptions();
        this.delivery = addressDelivery;
        this.airportDeliveries = newAirports;
        this.deliveryAirportCodes = newAirports.isEmpty() ? null : newAirports.stream()
                .map(airport -> airport.airport().name())
                .collect(Collectors.joining(",", ",", ","));
        DeliveryOptions now = deliveryOptions();
        if (status == ListingStatus.ACTIVE && !Objects.equals(before, now)) {
            registerEvent(ListingDeliveryChanged.of(id.value(), now));
        }
    }

    public List<AirportDelivery> getAirportDeliveries() {
        return Objects.isNull(airportDeliveries) ? List.of() : List.copyOf(airportDeliveries);
    }

    /** The host's handover at this airport, if they offer one. */
    public Optional<AirportDelivery> airportDelivery(Airport airport) {
        return getAirportDeliveries().stream().filter(offer -> offer.airport() == airport).findFirst();
    }

    /**
     * Whether the host delivers to this point (an address search), measured from the real pick-up spot; the answer
     * says nothing more precise than yes or no.
     */
    public boolean deliversTo(double latitude, double longitude) {
        return deliveryEstimateTo(latitude, longitude).isPresent();
    }

    /**
     * Address delivery to this point as search shows it: whole kilometres and the fee before the trip dates; empty
     * when the host doesn't deliver there.
     */
    public Optional<DeliveryEstimate> deliveryEstimateTo(double latitude, double longitude) {
        if (Objects.isNull(delivery) || Objects.isNull(location)) {
            return Optional.empty();
        }
        double km = location.distanceKmTo(latitude, longitude);
        if (!delivery.covers(km)) {
            return Optional.empty();
        }
        int chargedKm = DeliveryOffer.chargedKm(km);
        return Optional.of(new DeliveryEstimate(chargedKm, delivery.feeFor(chargedKm), delivery.freeFromDays()));
    }

    public Set<Feature> getFeatures() {
        return Set.copyOf(features);
    }

    public Set<SharingGoal> getSharingGoals() {
        return Set.copyOf(sharingGoals);
    }

    // --- Internals ------------------------------------------------------------------------------------------------

    private void submit(Optional<Host> knownHost) {
        Set<ListingStep> missing = EnumSet.copyOf(ListingStep.REQUIRED_FOR_PUBLICATION);
        missing.removeAll(completedSteps);
        if (!missing.isEmpty()) {
            throw new BusinessRuleViolationException("Finish these steps before submitting: " + missing.stream()
                    .map(step -> step.name().toLowerCase().replace('_', ' '))
                    .collect(Collectors.joining(", ")));
        }
        if (!safetyStandards.isCurrent()) {
            throw new BusinessRuleViolationException("Acknowledge the current safety and quality standards");
        }
        List<UUID> processing = photos.stream().filter(photo -> !photo.processed()).map(CarPhoto::imageId).toList();
        if (!processing.isEmpty()) {
            throw new BusinessRuleViolationException("These photos are still processing: " + processing);
        }
        knownHost.ifPresent(Host::ensureCanList);
        if (knownHost.isPresent()) {
            goLive(knownHost.get());
        } else {
            this.status = ListingStatus.SUBMITTED;
        }
    }

    private void goLive(Host owner) {
        ensureOwnedBy(owner.getId());
        owner.ensureCanList();
        Guard.isTrue(photos.size() >= MIN_PHOTOS,
                "Add at least " + MIN_PHOTOS + " photo before publishing");
        this.status = ListingStatus.ACTIVE;
        Summary summary = summary();
        registerEvent(CarListed.of(id.value(), hostId.value(), dailyPrice, availability.bookingMode().name(),
                availability.advanceNotice().duration().toHours(), availability.minTripDays(),
                availability.maxTripDays(), summary.carName(), summary.thumbnailUrl(), summary.city(),
                summary.pickupAddress(), summary.pickupLatitude(), summary.pickupLongitude(),
                summary.pickupInstructions(), deliveryOptions(), securityDeposit,
                rentalTerms.dailyMileageLimit(), rentalTerms.extraKmFee()));
    }

    /** Delivery as Booking copies it; {@code null} when the host does not deliver at all. */
    private DeliveryOptions deliveryOptions() {
        List<AirportDeliveryOption> airports = getAirportDeliveries().stream()
                .map(offer -> new AirportDeliveryOption(offer.airport().name(), offer.airport().displayName(),
                        offer.airport().latitude(), offer.airport().longitude(), offer.fee(),
                        offer.handover().name(), offer.instructions()))
                .toList();
        if (Objects.isNull(delivery) && airports.isEmpty()) {
            return null;
        }
        return Objects.isNull(delivery)
                ? new DeliveryOptions(null, null, null, null, airports)
                : new DeliveryOptions(delivery.radiusKm(), delivery.baseFee(), delivery.feePerKm(),
                        delivery.freeFromDays(), airports);
    }

    private void ensureCarCurrency(String currency) {
        Guard.isTrue(Objects.isNull(dailyPrice) || dailyPrice.currency().equals(currency),
                "delivery fees must be in the car's currency");
    }

    /**
     * Where anyone may see the car before booking: an area around the pick-up spot, the same on every visit
     * ({@link Location#approximate}); {@code null} before step CAR.
     */
    public ApproximateLocation approximateLocation() {
        return Objects.isNull(location) ? null : location.approximate(id.value());
    }

    /** The car's name ("Volkswagen Golf 2019"), for Booking's trip pages and emails; {@code null} before step CAR. */
    public String carName() {
        return Objects.isNull(car) ? null : "%s %s %d".formatted(car.make(), car.model(), car.year());
    }

    /** The cover photo's thumbnail, once Media processed it; {@code null} otherwise. */
    public String thumbnailUrl() {
        if (photos.isEmpty()) {
            return null;
        }
        CarPhoto cover = photos.getFirst();
        return cover.processed() ? cover.urls().thumbnailUrl() : null;
    }

    /**
     * What Booking copies to show the car on trips: name, cover thumbnail, city and the pick-up spot (address, the
     * host's pin and instructions).
     */
    private record Summary(String carName, String thumbnailUrl, String city, String pickupAddress,
                           Double pickupLatitude, Double pickupLongitude, String pickupInstructions) {
    }

    private Summary summary() {
        if (Objects.isNull(location)) {
            return new Summary(carName(), thumbnailUrl(), null, null, null, null, null);
        }
        return new Summary(carName(), thumbnailUrl(), location.city(), location.address(), location.latitude(),
                location.longitude(), location.pickupInstructions());
    }

    /** Tells Booking when an active car's summary changed. */
    private void publishSummaryChangeSince(Summary before) {
        Summary now = summary();
        if (status == ListingStatus.ACTIVE && !now.equals(before)) {
            registerEvent(ListingSummaryChanged.of(id.value(), now.carName(), now.thumbnailUrl(), now.city(),
                    now.pickupAddress(), now.pickupLatitude(), now.pickupLongitude(), now.pickupInstructions()));
        }
    }

    /** A known image must be this host's; an unknown one is still processing (or will be rejected). */
    private CarPhoto photoFor(ImageId imageId, Collection<HostImage> knownImages) {
        Optional<HostImage> known = knownImages.stream().filter(image -> image.getId().equals(imageId)).findFirst();
        if (known.isPresent() && !known.get().uploadedBy(hostId)) {
            throw new BusinessRuleViolationException("Photo %s was uploaded by someone else".formatted(imageId));
        }
        return known.map(CarPhoto::of).orElseGet(() -> photos.stream()
                .filter(photo -> photo.shows(imageId))
                .findFirst()
                .orElseGet(() -> CarPhoto.processing(imageId)));
    }

    private void ensureEligible(Car newCar, CarCondition newCondition, int currentYear) {
        if (newCar.ageIn(currentYear) > MAX_CAR_AGE_YEARS) {
            throw new BusinessRuleViolationException(
                    "Only cars up to %d years old can be listed".formatted(MAX_CAR_AGE_YEARS));
        }
        if (Objects.nonNull(newCondition) && !newCondition.cleanTitle()) {
            throw new BusinessRuleViolationException(
                    "Cars that were declared a total loss (salvage, rebuilt or flood title) cannot be listed");
        }
        if (Objects.nonNull(newCondition) && newCondition.odometer() == OdometerRange.OVER_200K) {
            throw new BusinessRuleViolationException("Only cars with fewer than 200,000 km can be listed");
        }
    }

    private boolean isLive() {
        return status == ListingStatus.ACTIVE || status == ListingStatus.PAUSED
                || status == ListingStatus.SUBMITTED;
    }

    private void markPhotosStep() {
        if (photos.isEmpty()) {
            Set<ListingStep> steps = EnumSet.noneOf(ListingStep.class);
            steps.addAll(completedSteps);
            steps.remove(ListingStep.PHOTOS);
            this.completedSteps = steps;
        } else {
            complete(ListingStep.PHOTOS);
        }
    }

    private void complete(ListingStep step) {
        Set<ListingStep> steps = EnumSet.noneOf(ListingStep.class);
        steps.addAll(completedSteps);
        steps.add(step);
        this.completedSteps = steps;
    }

    private static Money validPrice(Money price) {
        Guard.notNull(price, "dailyPrice");
        Guard.isTrue(price.isPositive(), "dailyPrice must be above zero");
        return price;
    }

    private static String validDescription(String description) {
        if (Objects.isNull(description) || description.isBlank()) {
            return null;
        }
        String text = description.strip();
        Guard.isTrue(text.length() <= MAX_DESCRIPTION_LENGTH,
                "description must be at most " + MAX_DESCRIPTION_LENGTH + " characters");
        return text;
    }

    private static Set<Feature> copyOf(Set<Feature> features) {
        return (Objects.isNull(features) || features.isEmpty()) ? EnumSet.noneOf(Feature.class) : EnumSet.copyOf(features);
    }
}
