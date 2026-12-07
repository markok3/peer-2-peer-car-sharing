package com.carsharing.renters.domain.model;

import com.carsharing.renters.domain.enums.RenterStatus;
import com.carsharing.renters.events.DriverLicenseSubmitted;
import com.carsharing.renters.events.DriverLicenseVerified;
import com.carsharing.renters.events.RenterClosed;
import com.carsharing.renters.events.RenterRegistered;
import com.carsharing.renters.events.RenterSuspended;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.Email;
import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.PersonName;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
 * Aggregate root: the account of a person who rents cars. A renter can book once their driver's license is verified.
 * <p>
 * Opened on the first login of a user of the Keycloak realm {@code renters}; the id is that user's {@code sub}.
 * Keycloak owns the credentials, the name and the email: they are copied here on every login.
 * A renter account never lists cars; hosts have their own, unrelated accounts and logins.
 * <p>
 * Also the persisted model (table {@code renters.renter_accounts}). The protected no-arg constructor is for JPA only;
 * state changes only through the business methods below.
 */
@Entity
@Table(name = "renter_accounts", schema = "renters")
@Audited
@AuditTable(value = "renter_accounts_aud", schema = "renters")
@SQLDelete(sql = "UPDATE renters.renter_accounts SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class RenterAccount extends BaseAggregateRoot {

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
    private RenterStatus status;

    private RenterAccount(RenterId id, PersonName name, Email email, RenterStatus status) {
        this.id = Guard.notNull(id, "id");
        this.name = Guard.notNull(name, "name");
        this.email = Guard.notNull(email, "email");
        this.status = Guard.notNull(status, "status");
    }

    /**
     * First login of a renter: links the Keycloak user to a new renter account with the same id.
     */
    public static RenterAccount open(RenterId keycloakUserId, PersonName name, Email email) {
        RenterAccount renter = new RenterAccount(keycloakUserId, name, email, RenterStatus.ACTIVE);
        renter.registerEvent(RenterRegistered.of(renter.id.value(), email.value()));
        return renter;
    }

    /**
     * Later logins: copies the name and email the renter keeps in Keycloak. Allowed in any status, because
     * Keycloak is the source of truth for both.
     */
    public void syncProfile(PersonName name, Email email) {
        this.name = Guard.notNull(name, "name");
        this.email = Guard.notNull(email, "email");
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

    /**
     * Back-office step, done by staff.
     */
    public void verifyDriverLicense(LocalDate today) {
        ensureActive();
        if (Objects.isNull(driverLicense)) {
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

    /**
     * Staff blocks the account. Booking reacts by refusing new bookings.
     */
    public void suspend() {
        ensureActive();
        this.status = RenterStatus.SUSPENDED;
        registerEvent(RenterSuspended.of(id.value()));
    }

    /**
     * The renter closes their own account. Booking reacts by refusing new bookings.
     */
    public void close() {
        ensureActive();
        this.status = RenterStatus.CLOSED;
        registerEvent(RenterClosed.of(id.value()));
    }

    private void ensureActive() {
        if (status != RenterStatus.ACTIVE) {
            throw new BusinessRuleViolationException("Renter account %s is %s".formatted(id,
                    status.name().toLowerCase()));
        }
    }
}
