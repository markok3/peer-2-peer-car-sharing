package com.carsharing.accounts.domain.model;

import com.carsharing.accounts.events.DriverLicenseSubmitted;
import com.carsharing.accounts.events.DriverLicenseVerified;
import com.carsharing.accounts.events.RenterDeactivated;
import com.carsharing.accounts.events.RenterRegistered;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.Guard;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.LocalDate;
import lombok.Getter;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.Audited;
import org.jmolecules.ddd.types.AggregateRoot;

/**
 * Aggregate root: the account of a person who rents cars. A renter can book once their driver's license is verified.
 * Renter and host are separate accounts: a renter account can never list cars.
 * <p>
 * This class is also the persisted model (table {@code accounts.renter_accounts}). The jMolecules ByteBuddy plugin
 * makes it a JPA {@code @Entity}, adds the no-arg constructor JPA needs and {@code equals}/{@code hashCode} by id,
 * so only table and column details are written here. State changes only through the business methods below.
 */
@Table(name = "renter_accounts", schema = "accounts")
@Audited
@SQLDelete(sql = "UPDATE accounts.renter_accounts SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
public class RenterAccount extends BaseAggregateRoot implements AggregateRoot<RenterAccount, RenterId> {

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private RenterId id;

    @Embedded
    private PersonName name;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "email"))
    private Email email;

    /**
     * {@code null} until the renter submits a license (all {@code license_*} columns are then NULL).
     */
    @Embedded
    @AttributeOverride(name = "number", column = @Column(name = "license_number"))
    @AttributeOverride(name = "issuedOn", column = @Column(name = "license_issued_on"))
    @AttributeOverride(name = "expiresOn", column = @Column(name = "license_expires_on"))
    @AttributeOverride(name = "verified", column = @Column(name = "license_verified"))
    private DriverLicense driverLicense;

    @Enumerated(EnumType.STRING)
    private AccountStatus status;

    private RenterAccount(RenterId id, PersonName name, Email email, DriverLicense driverLicense,
                          AccountStatus status) {
        this.id = Guard.notNull(id, "id");
        this.name = Guard.notNull(name, "name");
        this.email = Guard.notNull(email, "email");
        this.driverLicense = driverLicense;
        this.status = Guard.notNull(status, "status");
    }

    public static RenterAccount register(PersonName name, Email email) {
        RenterAccount renter = new RenterAccount(RenterId.newId(), name, email, null, AccountStatus.ACTIVE);
        renter.registerEvent(RenterRegistered.of(renter.id.value(), email.value()));
        return renter;
    }


    public void rename(PersonName newName) {
        ensureActive();
        this.name = Guard.notNull(newName, "name");
    }

    /**
     * Submitting a (new) license replaces the old one and needs verification again.
     */
    public void submitDriverLicense(String number, LocalDate issuedOn, LocalDate expiresOn, LocalDate today) {
        ensureActive();
        DriverLicense license = DriverLicense.submitted(number, issuedOn, expiresOn);
        if (license.isExpiredOn(today)) {
            throw new BusinessRuleViolationException("The driver's license has already expired");
        }
        this.driverLicense = license;
        registerEvent(DriverLicenseSubmitted.of(id.value()));
    }

    public void verifyDriverLicense(LocalDate today) {
        ensureActive();
        if (driverLicense == null) {
            throw new BusinessRuleViolationException("No driver's license has been submitted");
        }
        if (driverLicense.verified()) {
            throw new BusinessRuleViolationException("The driver's license is already verified");
        }
        if (driverLicense.isExpiredOn(today)) {
            throw new BusinessRuleViolationException("An expired driver's license cannot be verified");
        }
        this.driverLicense = driverLicense.markVerified();
        registerEvent(DriverLicenseVerified.of(id.value(), driverLicense.expiresOn()));
    }

    public void deactivate() {
        ensureActive();
        this.status = AccountStatus.DEACTIVATED;
        registerEvent(RenterDeactivated.of(id.value()));
    }

    private void ensureActive() {
        if (status != AccountStatus.ACTIVE) {
            throw new BusinessRuleViolationException("Renter account %s is deactivated".formatted(id));
        }
    }
}
