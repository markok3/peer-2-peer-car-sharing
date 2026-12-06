package com.carsharing.accounts.domain.model;

import com.carsharing.accounts.events.DriverLicenseSubmitted;
import com.carsharing.accounts.events.DriverLicenseVerified;
import com.carsharing.accounts.events.RenterDeactivated;
import com.carsharing.accounts.events.RenterRegistered;
import com.carsharing.shared.domain.AggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.Guard;
import java.time.LocalDate;
import lombok.Getter;

/**
 * Aggregate root: the account of a person who rents cars. A renter can book once their driver's license is verified.
 * Renter and host are separate accounts: a renter account can never list cars.
 */
@Getter
public class RenterAccount extends AggregateRoot<RenterId> {

    private final RenterId id;
    private PersonName name;
    private final Email email;
    private DriverLicense driverLicense;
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

    /**
     * Rebuilds a renter account from storage. Raises no events.
     */
    public static RenterAccount rehydrate(RenterId id, PersonName name, Email email, DriverLicense driverLicense,
                                          AccountStatus status) {
        return new RenterAccount(id, name, email, driverLicense, status);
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
