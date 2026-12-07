package com.carsharing.hosts.domain.model;

import com.carsharing.hosts.domain.enums.HostStatus;
import com.carsharing.hosts.domain.enums.OnboardingItem;
import com.carsharing.hosts.events.HostActivated;
import com.carsharing.hosts.events.HostClosed;
import com.carsharing.hosts.events.HostRegistered;
import com.carsharing.hosts.events.HostSuspended;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.Email;
import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.PersonName;
import com.carsharing.shared.domain.PhoneNumber;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Aggregate root: the account of a person who lists cars, as an independent contractor of the platform.
 * <p>
 * Opened on the first login of a user of the Keycloak realm {@code hosts}; the id is that user's {@code sub}.
 * Keycloak owns the credentials, the name and the email: they are copied here on every login.
 * A new host is {@code ONBOARDING}; it becomes {@code ACTIVE} (and may list cars) once it has a profile photo, a
 * verified mobile number, a driver's license of an adult of at least {@value #MIN_HOST_AGE} that has not expired, a
 * payout account and the current contractor agreement accepted ({@link #missingForActivation}). These are the host
 * steps of listing a first car; they are done once per account. A host account never books cars; renters have their
 * own logins.
 * <p>
 * Also the persisted model (table {@code hosts.host_accounts}).
 */
@Entity
@Table(name = "host_accounts", schema = "hosts")
@Audited
@AuditTable(value = "host_accounts_aud", schema = "hosts")
@SQLDelete(sql = "UPDATE hosts.host_accounts SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class HostAccount extends BaseAggregateRoot {

    public static final int MIN_HOST_AGE = 21;

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private HostId id;

    @Embedded
    private PersonName name;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "email"))
    private Email email;

    /** {@code null} until the host enters one. */
    @Embedded
    @AttributeOverride(name = "iban", column = @Column(name = "payout_iban"))
    @AttributeOverride(name = "accountHolder", column = @Column(name = "payout_account_holder"))
    private PayoutAccount payoutAccount;

    /** {@code null} until the host accepts the contractor agreement. */
    @Embedded
    @AttributeOverride(name = "version", column = @Column(name = "agreement_version"))
    @AttributeOverride(name = "acceptedOn", column = @Column(name = "agreement_accepted_on"))
    private ContractorAgreement agreement;

    /** A public Media image uploaded by this host, with its URLs; {@code null} until the host adds one. */
    @Embedded
    private ProfilePhoto profilePhoto;

    /** Only ever a verified number; {@code null} until the host verifies one. */
    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "phone_number"))
    private PhoneNumber phoneNumber;

    /** {@code null} until the host enters it. */
    @Embedded
    @AttributeOverride(name = "country", column = @Column(name = "license_country"))
    @AttributeOverride(name = "number", column = @Column(name = "license_number"))
    @AttributeOverride(name = "firstName", column = @Column(name = "license_first_name"))
    @AttributeOverride(name = "lastName", column = @Column(name = "license_last_name"))
    @AttributeOverride(name = "dateOfBirth", column = @Column(name = "license_date_of_birth"))
    @AttributeOverride(name = "expiresOn", column = @Column(name = "license_expires_on"))
    private DriverLicense driverLicense;

    @Enumerated(EnumType.STRING)
    private HostStatus status;

    private HostAccount(HostId id, PersonName name, Email email, HostStatus status) {
        this.id = Guard.notNull(id, "id");
        this.name = Guard.notNull(name, "name");
        this.email = Guard.notNull(email, "email");
        this.status = Guard.notNull(status, "status");
    }

    /**
     * First login of a host: links the Keycloak user to a new host account with the same id. Starts onboarding.
     */
    public static HostAccount open(HostId keycloakUserId, PersonName name, Email email) {
        HostAccount host = new HostAccount(keycloakUserId, name, email, HostStatus.ONBOARDING);
        host.registerEvent(HostRegistered.of(host.id.value(), email.value()));
        return host;
    }

    /**
     * Later logins: copies the name and email the host keeps in Keycloak. Allowed in any status, because Keycloak is
     * the source of truth for both.
     */
    public void syncProfile(PersonName name, Email email) {
        this.name = Guard.notNull(name, "name");
        this.email = Guard.notNull(email, "email");
    }

    /** Step "Profile photo": the image must be a public image this host uploaded and Media processed. */
    public void changeProfilePhoto(UploadedImage image) {
        ensureOpen();
        Guard.notNull(image, "image");
        if (!image.uploadedBy(id)) {
            throw new BusinessRuleViolationException("Only an image you uploaded can be your profile photo");
        }
        this.profilePhoto = ProfilePhoto.of(image);
    }

    /** Media reprocessed the profile photo's image: keep its new URLs. Idempotent; older versions are ignored. */
    public void imageReprocessed(UploadedImage image) {
        if (Objects.nonNull(profilePhoto) && profilePhoto.shows(image.getId())
                && image.getSpecVersion() > profilePhoto.specVersion()) {
            this.profilePhoto = ProfilePhoto.of(image);
        }
    }

    /** Step "Mobile number", first half: a code may be sent only for an open account. */
    public PhoneNumber startPhoneVerification(PhoneNumber number) {
        ensureOpen();
        return Guard.notNull(number, "phoneNumber");
    }

    /** Step "Mobile number", second half: the number is kept only once the host proved they control it. */
    public void confirmPhoneNumber(PhoneNumber number, boolean codeAccepted) {
        ensureOpen();
        Guard.notNull(number, "phoneNumber");
        if (!codeAccepted) {
            throw new BusinessRuleViolationException("The code is wrong or has expired; ask for a new one");
        }
        this.phoneNumber = number;
    }

    /**
     * Step "Mobile number" while phone verification is turned off ({@code app.hosts.phone-verification-required}):
     * the number is kept as entered, without proof that the host controls it.
     */
    public void changePhoneNumber(PhoneNumber number) {
        ensureOpen();
        this.phoneNumber = Guard.notNull(number, "phoneNumber");
    }

    /**
     * Step "Driver's license": it must not be expired and the host must be at least {@value #MIN_HOST_AGE}.
     */
    public void submitDriverLicense(DriverLicense license, LocalDate today) {
        ensureOpen();
        Guard.notNull(license, "driverLicense");
        if (license.isExpiredOn(today)) {
            throw new BusinessRuleViolationException("The driver's license has expired");
        }
        if (license.holderAgeOn(today) < MIN_HOST_AGE) {
            throw new BusinessRuleViolationException("Hosts must be at least %d years old".formatted(MIN_HOST_AGE));
        }
        this.driverLicense = license;
    }

    /** Sets or replaces where earnings are paid (step "Payout"; no payment provider yet, only saved). */
    public void changePayoutAccount(PayoutAccount payoutAccount) {
        ensureOpen();
        this.payoutAccount = Guard.notNull(payoutAccount, "payoutAccount");
    }

    /** Accepting the agreement again (for example a newer version) replaces the old acceptance. */
    public void acceptAgreement(String version, LocalDate today) {
        ensureOpen();
        this.agreement = ContractorAgreement.accept(version, today);
    }

    /**
     * Ends onboarding. From now on the host may list cars (Listing learns it from {@link HostActivated}).
     */
    public void activate() {
        if (status != HostStatus.ONBOARDING) {
            throw new BusinessRuleViolationException("Only an onboarding host can be activated; host %s is %s"
                    .formatted(id, status.name().toLowerCase()));
        }
        Set<OnboardingItem> missing = missingForActivation();
        if (!missing.isEmpty()) {
            throw new BusinessRuleViolationException("Before hosting, add: " + missing.stream()
                    .map(item -> item.name().toLowerCase().replace('_', ' '))
                    .collect(Collectors.joining(", ")));
        }
        this.status = HostStatus.ACTIVE;
        registerEvent(HostActivated.of(id.value()));
    }

    /** What is still missing before the account can be activated; empty when nothing is. */
    public Set<OnboardingItem> missingForActivation() {
        Set<OnboardingItem> missing = EnumSet.noneOf(OnboardingItem.class);
        if (Objects.isNull(profilePhoto)) {
            missing.add(OnboardingItem.PROFILE_PHOTO);
        }
        if (Objects.isNull(phoneNumber)) {
            missing.add(OnboardingItem.PHONE_NUMBER);
        }
        if (Objects.isNull(driverLicense)) {
            missing.add(OnboardingItem.DRIVER_LICENSE);
        }
        if (Objects.isNull(payoutAccount)) {
            missing.add(OnboardingItem.PAYOUT_ACCOUNT);
        }
        if (Objects.isNull(agreement) || !agreement.isCurrent()) {
            missing.add(OnboardingItem.CONTRACTOR_AGREEMENT);
        }
        return missing;
    }

    /** Staff blocks the account. Listing delists the host's cars. */
    public void suspend() {
        ensureOpen();
        this.status = HostStatus.SUSPENDED;
        registerEvent(HostSuspended.of(id.value()));
    }

    /** The host closes their own account. Listing delists the host's cars. */
    public void close() {
        ensureOpen();
        this.status = HostStatus.CLOSED;
        registerEvent(HostClosed.of(id.value()));
    }

    /** Onboarding and active hosts can still change things; suspended and closed ones cannot. */
    private void ensureOpen() {
        if (status != HostStatus.ONBOARDING && status != HostStatus.ACTIVE) {
            throw new BusinessRuleViolationException("Host account %s is %s".formatted(id,
                    status.name().toLowerCase()));
        }
    }
}
