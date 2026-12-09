package com.carsharing.favourites.domain.model;

import com.carsharing.favourites.domain.enums.CarStatus;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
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
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Aggregate root: Favourites' local copy of a listed car, as a favourite's card shows it, and whether it can still be
 * rented. Its id is the listing's id. Filled and kept up to date only from Listing (its events, or its open host
 * service the first time a car listed before Favourites existed is saved); renters never change it.
 * <p>
 * Decides whether a renter may save the car ({@link #ensureCanBeSaved()}). Also the persisted model (table
 * {@code favourites.cars}).
 */
@Entity
@Table(name = "cars", schema = "favourites")
@Audited
@AuditTable(value = "cars_aud", schema = "favourites")
@SQLDelete(sql = "UPDATE favourites.cars SET deleted = true, deleted_at = now() WHERE listing_id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class Car extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "listing_id"))
    private ListingId listingId;

    @Embedded
    private CarDetails details;

    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "daily_price_amount"))
    @AttributeOverride(name = "currency", column = @Column(name = "daily_price_currency"))
    private Money dailyPrice;

    @Enumerated(EnumType.STRING)
    private CarStatus status;

    private Car(ListingId listingId, CarDetails details, Money dailyPrice, CarStatus status) {
        this.listingId = Guard.notNull(listingId, "listingId");
        this.details = Guard.notNull(details, "details");
        this.dailyPrice = Guard.notNull(dailyPrice, "dailyPrice");
        this.status = Guard.notNull(status, "status");
    }

    /** Listing put the car live ({@code CarListed}). */
    public static Car listed(ListingId listingId, CarDetails details, Money dailyPrice) {
        return new Car(listingId, details, dailyPrice, CarStatus.LISTED);
    }

    /** A copy of a car as Listing reports it now, for a car listed before Favourites existed. */
    public static Car copyOf(ListedCar listed) {
        Guard.notNull(listed, "listed");
        return new Car(listed.listingId(), listed.details(), listed.dailyPrice(), listed.status());
    }

    @Override
    public ListingId getId() {
        return listingId;
    }

    /** Listing put the car live again (first time, resumed after a pause, or relisted). */
    public void relist(CarDetails newDetails, Money newDailyPrice) {
        this.details = Guard.notNull(newDetails, "details");
        this.dailyPrice = Guard.notNull(newDailyPrice, "dailyPrice");
        this.status = CarStatus.LISTED;
    }

    /** The car's name, cover photo or city changed. */
    public void describe(CarDetails newDetails) {
        this.details = Guard.notNull(newDetails, "details");
    }

    public void reprice(Money newDailyPrice) {
        this.dailyPrice = Guard.notNull(newDailyPrice, "dailyPrice");
    }

    /** The host snoozed the car. Favourites keep it, marked as not available right now. */
    public void pause() {
        this.status = CarStatus.PAUSED;
    }

    /** The car was taken off the market. Favourites keep it, marked as no longer listed. */
    public void delist() {
        this.status = CarStatus.DELISTED;
    }

    public boolean isListed() {
        return status == CarStatus.LISTED;
    }

    /** Only a car that is listed right now can be saved; one already saved stays when it is paused or delisted. */
    public void ensureCanBeSaved() {
        if (!isListed()) {
            throw new BusinessRuleViolationException("This car isn't listed right now, so it can't be saved");
        }
    }
}
