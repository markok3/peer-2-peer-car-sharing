package com.carsharing.booking.domain.model;

import com.carsharing.booking.domain.exception.RenterCannotBookException;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.DateRange;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.Objects;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Booking's own view of a renter account (host accounts never appear here, so hosts cannot book): whether their driver's license is verified, and until when.
 * Kept up to date from Renters events. Persisted in {@code booking.renters}.
 */
@Entity
@Table(name = "renters", schema = "booking")
@Audited
@AuditTable(value = "renters_aud", schema = "booking")
@SQLDelete(sql = "UPDATE booking.renters SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class Renter extends BaseAggregateRoot {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private RenterId id;

    /**
     * {@code null} while the license is not verified.
     */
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
     * Throws when this renter may not book the period: the account must be active and the license verified and
     * valid for the whole rental.
     */
    public void ensureCanRent(DateRange period) {
        if (!canRent(period)) {
            throw new RenterCannotBookException(id);
        }
    }

    /**
     * The license must be verified and valid for the whole rental.
     */
    public boolean canRent(DateRange period) {
        return active && Objects.nonNull(licenseValidUntil) && licenseValidUntil.isAfter(period.endDate());
    }
}
