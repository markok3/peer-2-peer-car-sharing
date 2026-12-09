package com.carsharing.renters.domain.model;

import com.carsharing.renters.domain.enums.RenterStatus;
import com.carsharing.renters.domain.enums.LicenseCheckStatus;
import com.carsharing.renters.domain.enums.RestrictionKind;
import com.carsharing.renters.domain.enums.RestrictionReason;
import com.carsharing.renters.events.DriverLicenseVerified;
import com.carsharing.renters.events.LicenseCheckNeedsRetry;
import com.carsharing.renters.events.RenterClosed;
import com.carsharing.renters.events.RenterContactDetailsChanged;
import com.carsharing.renters.events.RenterEmailChangeRequested;
import com.carsharing.renters.events.RenterEmailChanged;
import com.carsharing.renters.events.RenterPasswordChanged;
import com.carsharing.renters.events.RenterRegistered;
import com.carsharing.renters.events.RenterReinstated;
import com.carsharing.renters.events.RenterTerminated;
import com.carsharing.renters.events.RenterSuspended;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.Email;
import com.carsharing.shared.domain.FieldRuleViolationException;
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
import java.time.Instant;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Aggregate root: the account of a person who rents cars. A renter can book once their driver's license is verified,
 * which only the ID verification provider does ({@link #licenseCheckDecided}).
 * <p>
 * Opened on the first login of a user of the Keycloak realm {@code renters}; the id is that user's {@code sub}.
 * Keycloak owns the credentials, the name and the email: they are copied here on every login. The renter changes
 * them in the app ({@link #changeName}, {@link #requestEmailChange}, {@link #passwordChanged}); the application
 * service changes Keycloak in the same step.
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

    /** A verified license is checked again only when it expires within this many days. */
    public static final int RECHECK_DAYS = 30;

    /** The longest note staff may give when they reinstate an account. */
    public static final int MAX_REINSTATEMENT_NOTE = 1000;

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private RenterId id;

    @Embedded
    private PersonName name;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "email"))
    private Email email;

    /**
     * {@code null} until the ID verification provider approves a license (all {@code license_*} columns are then NULL).
     */
    @Embedded
    @AttributeOverride(name = "number", column = @Column(name = "license_number"))
    @AttributeOverride(name = "issuedOn", column = @Column(name = "license_issued_on"))
    @AttributeOverride(name = "expiresOn", column = @Column(name = "license_expires_on"))
    @AttributeOverride(name = "verified", column = @Column(name = "license_verified"))
    private DriverLicense driverLicense;

    /** The latest automatic license check; {@code null} until the renter starts one. */
    @Embedded
    @AttributeOverride(name = "checkId", column = @Column(name = "license_check_id"))
    @AttributeOverride(name = "status", column = @Column(name = "license_check_status"))
    @AttributeOverride(name = "retryHint", column = @Column(name = "license_check_retry_hint"))
    @AttributeOverride(name = "startedAt", column = @Column(name = "license_check_started_at"))
    @AttributeOverride(name = "decidedAt", column = @Column(name = "license_check_decided_at"))
    private LicenseCheck licenseCheck;

    /** Optional emails the renter wants; see {@link EmailPreferences}. */
    @Embedded
    @AttributeOverride(name = "tripUpdates", column = @Column(name = "email_trip_updates"))
    @AttributeOverride(name = "tipsAndOffers", column = @Column(name = "email_tips_and_offers"))
    private EmailPreferences emailPreferences;

    /** A new email waiting for the renter to confirm it; {@code null} when none is (all {@code pending_email*} NULL). */
    @Embedded
    @AttributeOverride(name = "newEmail", column = @Column(name = "pending_email"))
    @AttributeOverride(name = "tokenHash", column = @Column(name = "pending_email_token_hash"))
    @AttributeOverride(name = "expiresAt", column = @Column(name = "pending_email_expires_at"))
    private PendingEmailChange pendingEmailChange;

    @Enumerated(EnumType.STRING)
    private RenterStatus status;

    /**
     * Staff's current suspension or termination with its statement of reasons (support v6); {@code null} while the
     * account is not restricted. Earlier ones are in the change history.
     */
    @Embedded
    @AttributeOverride(name = "kind", column = @Column(name = "restriction_kind"))
    @AttributeOverride(name = "reason", column = @Column(name = "restriction_reason"))
    @AttributeOverride(name = "statement", column = @Column(name = "restriction_statement"))
    @AttributeOverride(name = "decidedBy", column = @Column(name = "restriction_decided_by"))
    @AttributeOverride(name = "decidedAt", column = @Column(name = "restriction_decided_at"))
    @AttributeOverride(name = "appealUntil", column = @Column(name = "restriction_appeal_until"))
    private AccountRestriction restriction;

    private RenterAccount(RenterId id, PersonName name, Email email, RenterStatus status) {
        this.id = Guard.notNull(id, "id");
        this.name = Guard.notNull(name, "name");
        this.email = Guard.notNull(email, "email");
        this.status = Guard.notNull(status, "status");
        this.emailPreferences = EmailPreferences.defaults();
    }

    /**
     * First login of a renter: links the Keycloak user to a new renter account with the same id.
     */
    public static RenterAccount open(RenterId keycloakUserId, PersonName name, Email email) {
        RenterAccount renter = new RenterAccount(keycloakUserId, name, email, RenterStatus.ACTIVE);
        renter.registerEvent(RenterRegistered.of(renter.id.value(), email.value()));
        renter.shareContactDetails();
        return renter;
    }

    /**
     * Later logins: copies the name and email the renter keeps in Keycloak. Allowed in any status, because
     * Keycloak is the source of truth for both.
     */
    public void syncProfile(PersonName name, Email email) {
        boolean changed = !Objects.equals(this.name, name) || !Objects.equals(this.email, email);
        this.name = Guard.notNull(name, "name");
        this.email = Guard.notNull(email, "email");
        if (changed) {
            shareContactDetails();
        }
    }

    /**
     * The renter starts an automatic license check at the ID verification provider. Replaces an unfinished or
     * failed check. Not needed while the license is verified and valid for another {@value #RECHECK_DAYS} days.
     */
    public void startLicenseCheck(String checkId, Instant now, LocalDate today) {
        ensureCanStartLicenseCheck(today);
        this.licenseCheck = LicenseCheck.started(checkId, now);
    }

    /** Asked before a check is opened at the provider, so no provider session is opened for nothing. */
    public void ensureCanStartLicenseCheck(LocalDate today) {
        ensureActive();
        if (hasValidLicenseFor(today)) {
            throw new BusinessRuleViolationException("Your driver's license is already verified");
        }
    }

    /** Verified and valid for at least another {@value #RECHECK_DAYS} days: no new check is needed. */
    public boolean hasValidLicenseFor(LocalDate today) {
        return Objects.nonNull(driverLicense) && driverLicense.isValidOn(today.plusDays(RECHECK_DAYS));
    }

    /**
     * The provider decided about a check. The only way a license becomes verified: approved, a driver's license (not
     * an ID card or passport) and not expired. Anything else asks the renter to check again. A decision for a check
     * this account does not know, or for one already approved, changes nothing (decisions can arrive twice).
     */
    public void licenseCheckDecided(LicenseCheckResult result, LocalDate today, Instant now) {
        if (Objects.isNull(licenseCheck) || !licenseCheck.is(result.checkId())
                || licenseCheck.status() == LicenseCheckStatus.APPROVED || status != RenterStatus.ACTIVE) {
            return;
        }
        switch (result.outcome()) {
            case IN_REVIEW -> this.licenseCheck = licenseCheck.decided(LicenseCheckStatus.IN_REVIEW, null, now);
            case RETRY -> retry(Objects.requireNonNullElse(result.reason(),
                    "We couldn't verify your license. Please check again."), now);
            case APPROVED -> {
                if (!result.driverLicense()) {
                    retry("Use your driver's license, not an ID card or passport.", now);
                } else if (Objects.isNull(result.expiresOn()) || !result.expiresOn().isAfter(today)) {
                    retry("Your driver's license has expired.", now);
                } else {
                    this.driverLicense = DriverLicense.verifiedByProvider(
                            Objects.requireNonNullElse(result.number(), "unknown"), result.issuedOn(),
                            result.expiresOn());
                    this.licenseCheck = licenseCheck.decided(LicenseCheckStatus.APPROVED, null, now);
                    registerEvent(DriverLicenseVerified.of(id.value(), driverLicense.expiresOn()));
                }
            }
        }
    }

    private void retry(String hint, Instant now) {
        this.licenseCheck = licenseCheck.decided(LicenseCheckStatus.RETRY_NEEDED, hint, now);
        registerEvent(LicenseCheckNeedsRetry.of(id.value(), hint));
    }

    /**
     * Staff suspend the account with a statement of reasons (support v6). Booking refuses new bookings; the renter is
     * told why and how to appeal.
     */
    public void suspend(RestrictionReason reason, String statement, UUID staffId, Instant now) {
        ensureActive();
        restrict(AccountRestriction.decided(RestrictionKind.SUSPENSION, reason, statement, staffId, now),
                RenterStatus.SUSPENDED);
        registerEvent(RenterSuspended.of(id.value(), reason.name(), restriction.statement(), staffId,
                restriction.appealUntil()));
    }

    /**
     * Staff terminate the account (support v6): an active or suspended account is removed from the platform. Not
     * final: an appeal can reinstate it ({@link #reinstate}).
     */
    public void terminate(RestrictionReason reason, String statement, UUID staffId, Instant now) {
        if (status != RenterStatus.ACTIVE && status != RenterStatus.SUSPENDED) {
            throw new BusinessRuleViolationException("Only an active or suspended account can be terminated; "
                    + "renter account %s is %s".formatted(id, status.name().toLowerCase()));
        }
        restrict(AccountRestriction.decided(RestrictionKind.TERMINATION, reason, statement, staffId, now),
                RenterStatus.TERMINATED);
        registerEvent(RenterTerminated.of(id.value(), reason.name(), restriction.statement(), staffId,
                restriction.appealUntil()));
    }

    /**
     * Staff lift the suspension or termination (support v6), usually after an appeal: the account is active again.
     */
    public void reinstate(UUID staffId, String note) {
        if (!isRestricted()) {
            throw new BusinessRuleViolationException("Renter account %s is %s, not suspended or terminated"
                    .formatted(id, status.name().toLowerCase()));
        }
        Guard.notNull(staffId, "staffId");
        Guard.isTrue(Objects.isNull(note) || note.strip().length() <= MAX_REINSTATEMENT_NOTE,
                "The note may have at most %d characters".formatted(MAX_REINSTATEMENT_NOTE));
        this.status = RenterStatus.ACTIVE;
        this.restriction = null;
        registerEvent(RenterReinstated.of(id.value(), staffId, Objects.isNull(note) || note.isBlank() ? null
                : note.strip()));
    }

    /** Suspended or terminated by staff. */
    public boolean isRestricted() {
        return status == RenterStatus.SUSPENDED || status == RenterStatus.TERMINATED;
    }

    private void restrict(AccountRestriction decision, RenterStatus newStatus) {
        this.restriction = decision;
        this.status = newStatus;
    }

    /**
     * The renter closes their own account. Booking reacts by refusing new bookings.
     */
    public void close() {
        ensureActive();
        this.status = RenterStatus.CLOSED;
        registerEvent(RenterClosed.of(id.value()));
        shareContactDetails();
    }

    /** The renter chooses which optional emails they get. */
    public void changeEmailPreferences(EmailPreferences preferences) {
        ensureActive();
        this.emailPreferences = Guard.notNull(preferences, "emailPreferences");
        shareContactDetails();
    }

    /**
     * The renter changes their name in the app. The application service changes it in Keycloak too, which stays the
     * source of truth (later logins copy it back with {@link #syncProfile}).
     */
    public void changeName(PersonName name) {
        ensureActive();
        this.name = Guard.notNull(name, "name");
        shareContactDetails();
    }

    /**
     * The renter asks to change their email. Nothing changes until they confirm with the token sent to the new address
     * ({@link #confirmEmailChange}); a new request replaces an earlier one. The caller checked the current password
     * and that no other login uses the address.
     *
     * @param token a fresh random token; only its hash is kept
     */
    public void requestEmailChange(Email newEmail, String token, Instant now) {
        ensureActive();
        Guard.notNull(newEmail, "newEmail");
        if (newEmail.equals(email)) {
            throw new FieldRuleViolationException("newEmail", "This is already your email");
        }
        this.pendingEmailChange = PendingEmailChange.issue(newEmail, token, now);
        registerEvent(RenterEmailChangeRequested.of(id.value(), newEmail.value(), token, email.value(),
                pendingEmailChange.expiresAt()));
    }

    /**
     * The new email the token confirms; checks the token without changing anything (single use: once confirmed the
     * pending change is gone).
     */
    public Email emailConfirmedBy(String token, Instant now) {
        ensureActive();
        if (Objects.isNull(pendingEmailChange)) {
            throw new BusinessRuleViolationException(
                    "There is no email change waiting to be confirmed. It may be confirmed already or cancelled.");
        }
        if (Objects.isNull(token) || !pendingEmailChange.isConfirmedBy(token)) {
            throw new BusinessRuleViolationException(
                    "This confirmation link is not valid. Use the link from the latest email or ask for a new one.");
        }
        if (pendingEmailChange.isExpiredAt(now)) {
            throw new BusinessRuleViolationException("This confirmation link has expired. Ask for a new one.");
        }
        return pendingEmailChange.email();
    }

    /**
     * The renter proved they own the new address: it becomes the account's email (the application service changes the
     * login in Keycloak in the same step).
     */
    public void confirmEmailChange(String token, Instant now) {
        Email newEmail = emailConfirmedBy(token, now);
        Email oldEmail = this.email;
        this.email = newEmail;
        this.pendingEmailChange = null;
        registerEvent(RenterEmailChanged.of(id.value(), oldEmail.value(), newEmail.value()));
        shareContactDetails();
    }

    /** The renter drops the pending email change; the link stops working. Nothing to do when none is pending. */
    public void cancelEmailChange() {
        ensureActive();
        this.pendingEmailChange = null;
    }

    /**
     * The renter changed their password (Keycloak keeps it; the account only records that it happened, so the renter is
     * told).
     */
    public void passwordChanged() {
        ensureActive();
        registerEvent(RenterPasswordChanged.of(id.value()));
    }

    private void ensureActive() {
        if (status != RenterStatus.ACTIVE) {
            throw new BusinessRuleViolationException("Renter account %s is %s".formatted(id,
                    status.name().toLowerCase()));
        }
    }

    /**
     * Publishes the renter's whole contact as it is now ({@link RenterContactDetailsChanged}), so the modules that keep
     * a copy (Notifications, Messaging, Reviews, Damage claims, Support) stay in step without asking Renters.
     */
    private void shareContactDetails() {
        registerEvent(RenterContactDetailsChanged.of(id.value(), email.value(), name.firstName(), name.lastName(),
                emailPreferences.tripUpdates(), emailPreferences.tipsAndOffers(), status == RenterStatus.CLOSED));
    }
}
