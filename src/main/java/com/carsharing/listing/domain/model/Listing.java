package com.carsharing.listing.domain.model;

import com.carsharing.listing.domain.enums.Feature;
import com.carsharing.listing.domain.enums.ListingStatus;
import com.carsharing.listing.events.CarListed;
import com.carsharing.listing.events.ListingDelisted;
import com.carsharing.listing.events.ListingPriceChanged;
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
import java.net.URI;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.Audited;
import org.hibernate.type.SqlTypes;

/**
 * Aggregate root: a host's offer to rent out one car.
 * <p>
 * Rules: only the owning host changes it; the daily price is above zero; only ACTIVE listings appear in search
 * and can be booked.
 * <p>
 * Also the persisted model (table {@code listing.listings}). Car, rental terms,
 * location and price are embedded value objects (plain, searchable columns); features and photo URLs are JSONB.
 */
@Entity
@Table(name = "listings", schema = "listing")
@Audited
@SQLDelete(sql = "UPDATE listing.listings SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class Listing extends BaseAggregateRoot {

    public static final int MAX_PHOTOS = 20;

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private ListingId id;

    /**
     * The owning host account, referenced by id only.
     */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "host_id"))
    private HostId hostId;

    @Embedded
    private Car car;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "features", columnDefinition = "jsonb")
    private Set<Feature> features;

    @Embedded
    private RentalTerms rentalTerms;

    @Embedded
    private Location location;

    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "daily_price_amount"))
    @AttributeOverride(name = "currency", column = @Column(name = "daily_price_currency"))
    private Money dailyPrice;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "photo_urls", columnDefinition = "jsonb")
    private List<String> photoUrls;

    @Enumerated(EnumType.STRING)
    private ListingStatus status;

    private Listing(ListingId id, HostId hostId, Car car, Set<Feature> features, RentalTerms rentalTerms,
                    Location location, Money dailyPrice, List<String> photoUrls, ListingStatus status) {
        this.id = Guard.notNull(id, "id");
        this.hostId = Guard.notNull(hostId, "hostId");
        this.car = Guard.notNull(car, "car");
        this.features = copyOf(features);
        this.rentalTerms = Guard.notNull(rentalTerms, "rentalTerms");
        this.location = Guard.notNull(location, "location");
        this.dailyPrice = validPrice(dailyPrice);
        this.photoUrls = validPhotos(photoUrls);
        this.status = Guard.notNull(status, "status");
    }

    /**
     * A host starts a new listing. Only an active host may; it stays a DRAFT until published.
     * The host is passed in to check that rule; the listing keeps only the host's id.
     */
    public static Listing draft(Host host, Car car, Set<Feature> features, RentalTerms rentalTerms,
                                Location location, Money dailyPrice, List<String> photoUrls) {
        host.ensureCanList();
        return new Listing(ListingId.newId(), host.getId(), car, features, rentalTerms, location, dailyPrice, photoUrls,
                ListingStatus.DRAFT);
    }


    public void ensureOwnedBy(HostId actor) {
        if (!hostId.equals(actor)) {
            throw new ForbiddenOperationException("Only the host who owns listing %s can change it".formatted(id));
        }
    }

    public void updateCarDetails(Car newCar) {
        this.car = Guard.notNull(newCar, "car");
    }

    public void updateFeatures(Set<Feature> newFeatures) {
        this.features = copyOf(newFeatures);
    }

    public void updateRentalTerms(RentalTerms newTerms) {
        this.rentalTerms = Guard.notNull(newTerms, "rentalTerms");
    }

    public void relocate(Location newLocation) {
        this.location = Guard.notNull(newLocation, "location");
    }

    public void replacePhotos(List<String> newPhotoUrls) {
        this.photoUrls = validPhotos(newPhotoUrls);
    }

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

    /**
     * Makes the listing visible and bookable. Works for drafts and for delisted cars (relisting).
     * The owning host must still be an active host account.
     */
    public void publish(Host owner) {
        ensureOwnedBy(owner.getId());
        owner.ensureCanList();
        if (status == ListingStatus.ACTIVE) {
            throw new BusinessRuleViolationException("Listing %s is already active".formatted(id));
        }
        if (photoUrls.isEmpty()) {
            throw new BusinessRuleViolationException("Add at least one photo before publishing");
        }
        this.status = ListingStatus.ACTIVE;
        registerEvent(CarListed.of(id.value(), hostId.value(), dailyPrice));
    }

    public void delist() {
        if (status != ListingStatus.ACTIVE) {
            throw new BusinessRuleViolationException("Only an active listing can be delisted");
        }
        this.status = ListingStatus.DELISTED;
        registerEvent(ListingDelisted.of(id.value()));
    }

    /**
     * The owning host account was deactivated: an active listing is delisted, anything else stays as it is.
     * Idempotent, so a repeated event changes nothing.
     */
    public void delistBecauseHostLeft() {
        if (status == ListingStatus.ACTIVE) {
            delist();
        }
    }

    public boolean isActive() {
        return status == ListingStatus.ACTIVE;
    }

    private static Money validPrice(Money price) {
        Guard.notNull(price, "dailyPrice");
        Guard.isTrue(price.isPositive(), "dailyPrice must be above zero");
        return price;
    }

    private static Set<Feature> copyOf(Set<Feature> features) {
        return (Objects.isNull(features) || features.isEmpty()) ? EnumSet.noneOf(Feature.class) : EnumSet.copyOf(features);
    }

    private static List<String> validPhotos(List<String> urls) {
        List<String> photos = List.copyOf(Objects.requireNonNullElse(urls, List.of()));
        Guard.isTrue(photos.size() <= MAX_PHOTOS, "a listing can have at most " + MAX_PHOTOS + " photos");
        photos.forEach(url -> {
            String scheme = URI.create(url).getScheme();
            Guard.isTrue("https".equalsIgnoreCase(scheme) || "http".equalsIgnoreCase(scheme),
                    "photo URLs must be http(s): " + url);
        });
        return photos;
    }

    public Set<Feature> getFeatures() {
        return Set.copyOf(features);
    }
}
