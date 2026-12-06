package com.carsharing.listing.domain.model;

import com.carsharing.listing.events.CarListed;
import com.carsharing.listing.events.ListingDelisted;
import com.carsharing.listing.events.ListingPriceChanged;
import com.carsharing.shared.domain.AggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.ForbiddenOperationException;
import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.Money;
import java.net.URI;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import lombok.Getter;

/**
 * Aggregate root: a host's offer to rent out one car.
 * <p>
 * Rules: only the owning host changes it; the daily price is above zero; only ACTIVE listings appear in search
 * and can be booked.
 */
@Getter
public class Listing extends AggregateRoot<ListingId> {

    public static final int MAX_PHOTOS = 20;

    private final ListingId id;
    private final HostId hostId;
    private Car car;
    private Set<Feature> features;
    private RentalTerms rentalTerms;
    private Location location;
    private Money dailyPrice;
    private List<String> photoUrls;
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
     * A host starts a new listing. It stays a DRAFT until published.
     */
    public static Listing draft(HostId hostId, Car car, Set<Feature> features, RentalTerms rentalTerms,
                                Location location, Money dailyPrice, List<String> photoUrls) {
        return new Listing(ListingId.newId(), hostId, car, features, rentalTerms, location, dailyPrice, photoUrls,
                ListingStatus.DRAFT);
    }

    /**
     * Rebuilds a listing from storage. Raises no events.
     */
    public static Listing rehydrate(ListingId id, HostId hostId, Car car, Set<Feature> features,
                                    RentalTerms rentalTerms, Location location, Money dailyPrice,
                                    List<String> photoUrls, ListingStatus status) {
        return new Listing(id, hostId, car, features, rentalTerms, location, dailyPrice, photoUrls, status);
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
     */
    public void publish() {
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

    public boolean isActive() {
        return status == ListingStatus.ACTIVE;
    }

    private static Money validPrice(Money price) {
        Guard.notNull(price, "dailyPrice");
        Guard.isTrue(price.isPositive(), "dailyPrice must be above zero");
        return price;
    }

    private static Set<Feature> copyOf(Set<Feature> features) {
        return (features == null || features.isEmpty()) ? EnumSet.noneOf(Feature.class) : EnumSet.copyOf(features);
    }

    private static List<String> validPhotos(List<String> urls) {
        List<String> photos = urls == null ? List.of() : List.copyOf(urls);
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
