package com.carsharing.booking.domain.model;

import com.carsharing.shared.domain.AggregateRoot;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.Guard;
import java.time.LocalDate;
import lombok.Getter;

/**
 * Booking's own view of a renter account (host accounts never appear here, so hosts cannot book): whether their driver's license is verified, and until when.
 * Kept up to date from Accounts events.
 */
@Getter
public class Renter extends AggregateRoot<RenterId> {

    private final RenterId id;
    private LocalDate licenseValidUntil;
    private boolean active;

    private Renter(RenterId id, LocalDate licenseValidUntil, boolean active) {
        this.id = Guard.notNull(id, "id");
        this.licenseValidUntil = licenseValidUntil;
        this.active = active;
    }

    public static Renter withVerifiedLicense(RenterId id, LocalDate licenseValidUntil) {
        return new Renter(id, Guard.notNull(licenseValidUntil, "licenseValidUntil"), true);
    }

    public static Renter rehydrate(RenterId id, LocalDate licenseValidUntil, boolean active) {
        return new Renter(id, licenseValidUntil, active);
    }

    public void licenseVerified(LocalDate validUntil) {
        this.licenseValidUntil = Guard.notNull(validUntil, "licenseValidUntil");
    }

    /**
     * A new license was submitted and is not verified yet.
     */
    public void licenseUnverified() {
        this.licenseValidUntil = null;
    }

    public void deactivate() {
        this.active = false;
    }

    /**
     * The license must be verified and valid for the whole rental.
     */
    public boolean canRent(DateRange period) {
        return active && licenseValidUntil != null && licenseValidUntil.isAfter(period.endDate());
    }
}
