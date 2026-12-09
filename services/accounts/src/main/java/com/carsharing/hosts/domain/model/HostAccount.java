package com.carsharing.hosts.domain.model;

import com.carsharing.hosts.domain.enums.HostStatus;
import com.carsharing.hosts.domain.enums.OnboardingItem;
import com.carsharing.hosts.events.HostActivated;
import com.carsharing.hosts.events.HostClosed;
import com.carsharing.hosts.events.HostContactDetailsChanged;
import com.carsharing.hosts.events.HostEmailChangeRequested;
import com.carsharing.hosts.events.HostEmailChanged;
import com.carsharing.hosts.events.HostPasswordChanged;
import com.carsharing.hosts.events.HostPublicProfileChanged;
import com.carsharing.hosts.events.HostRegistered;
import com.carsharing.hosts.events.HostReinstated;
import com.carsharing.hosts.events.HostSuspended;
import com.carsharing.hosts.events.HostTerminated;
import com.carsharing.hosts.domain.enums.RestrictionKind;
import com.carsharing.hosts.domain.enums.RestrictionReason;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.Email;
import com.carsharing.shared.domain.FieldRuleViolationException;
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
import java.time.Instant;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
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
 * Keycloak owns the credentials, the name and the email: they are copied here on every login. The host changes
 * them in the app ({@link #changeName}, {@link #requestEmailChange}, {@link #passwordChanged}); the application
 * service changes Keycloak in the same step.
 * A new host is {@code ONBOARDING}; it becomes {@code ACTIVE} (and may list cars) once it has a profile photo, a
 * verified mobile number, a
 * ready payout account (owned by Balances, asked through {@link com.carsharing.hosts.PayoutReadiness}; the old
 * {@code payout_iban} columns are no longer used) and the current contractor agreement accepted ({@link #missingForActivation}). These are the host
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

    /** The longest note staff may give when they reinstate an account. */
    public static final int MAX_REINSTATEMENT_NOTE = 1000;

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private HostId id;

    @Embedded
    private PersonName name;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "email"))
    private Email email;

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

    /** Optional emails the host wants; see {@link EmailPreferences}. */
    @Embedded
    @AttributeOverride(name = "tripUpdates", column = @Column(name = "email_trip_updates"))
    @AttributeOverride(name = "tipsAndOffers", column = @Column(name = "email_tips_and_offers"))
    private EmailPreferences emailPreferences;

    /** Optional text messages the host wants on their verified mobile number; see {@link SmsPreferences}. */
    @Embedded
    @AttributeOverride(name = "tripUpdates", column = @Column(name = "sms_trip_updates"))
    private SmsPreferences smsPreferences;

    /** A new email waiting for the host to confirm it; {@code null} when none is (all {@code pending_email*} NULL). */
    @Embedded
    @AttributeOverride(name = "newEmail", column = @Column(name = "pending_email"))
    @AttributeOverride(name = "tokenHash", column = @Column(name = "pending_email_token_hash"))
    @AttributeOverride(name = "expiresAt", column = @Column(name = "pending_email_expires_at"))
    private PendingEmailChange pendingEmailChange;

    @Enumerated(EnumType.STRING)
    private HostStatus status;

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

    /** Where a reinstated account goes back to: {@code ONBOARDING} or {@code ACTIVE}; {@code null} when not restricted. */
    @Enumerated(EnumType.STRING)
    private HostStatus statusBeforeRestriction;

    /**
     * When the public profile (first name, photo thumbnail) was last published as {@link HostPublicProfileChanged};
     * {@code null} for accounts opened before that event existed, until they are shared once.
     */
    @Column(name = "public_profile_shared_at")
    private Instant publicProfileSharedAt;

    private HostAccount(HostId id, PersonName name, Email email, HostStatus status) {
        this.id = Guard.notNull(id, "id");
        this.name = Guard.notNull(name, "name");
        this.email = Guard.notNull(email, "email");
        this.status = Guard.notNull(status, "status");
        this.emailPreferences = EmailPreferences.defaults();
        this.smsPreferences = SmsPreferences.defaults();
    }

    /**
     * First login of a host: links the Keycloak user to a new host account with the same id. Starts onboarding.
     */
    public static HostAccount open(HostId keycloakUserId, PersonName name, Email email) {
        HostAccount host = new HostAccount(keycloakUserId, name, email, HostStatus.ONBOARDING);
        host.registerEvent(HostRegistered.of(host.id.value(), email.value()));
        host.sharePublicProfile();
        host.shareContactDetails();
        return host;
    }

    /**
     * Later logins: copies the name and email the host keeps in Keycloak. Allowed in any status, because Keycloak is
     * the source of truth for both. An email that differs is published as {@link HostEmailChanged}, so modules that
     * keep the host's email (Balances) stay in step.
     */
    public void syncProfile(PersonName name, Email email) {
        String firstName = this.name.firstName();
        PersonName oldName = this.name;
        Email oldEmail = this.email;
        this.name = Guard.notNull(name, "name");
        this.email = Guard.notNull(email, "email");
        if (!oldEmail.equals(email)) {
            registerEvent(HostEmailChanged.of(id.value(), oldEmail.value(), email.value()));
        }
        if (!firstName.equals(name.firstName())) {
            sharePublicProfile();
        }
        if (!oldEmail.equals(email) || !oldName.equals(name)) {
            shareContactDetails();
        }
    }

    /** Step "Profile photo": the image must be a public image this host uploaded and Media processed. */
    public void changeProfilePhoto(UploadedImage image) {
        ensureOpen();
        Guard.notNull(image, "image");
        if (!image.uploadedBy(id)) {
            throw new BusinessRuleViolationException("Only an image you uploaded can be your profile photo");
        }
        this.profilePhoto = ProfilePhoto.of(image);
        sharePublicProfile();
    }

    /** Media reprocessed the profile photo's image: keep its new URLs. Idempotent; older versions are ignored. */
    public void imageReprocessed(UploadedImage image) {
        if (Objects.nonNull(profilePhoto) && profilePhoto.shows(image.getId())
                && image.getSpecVersion() > profilePhoto.specVersion()) {
            this.profilePhoto = ProfilePhoto.of(image);
            sharePublicProfile();
        }
    }

    /**
     * Accounts opened before {@link HostPublicProfileChanged} existed share their public profile once, so other
     * modules' copies are complete. Idempotent: an account that has shared it changes nothing.
     */
    public void shareUnsharedPublicProfile() {
        if (Objects.isNull(publicProfileSharedAt)) {
            sharePublicProfile();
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
        shareContactDetails();
    }


    /** Accepting the agreement again (for example a newer version) replaces the old acceptance. */
    public void acceptAgreement(String version, LocalDate today) {
        ensureOpen();
        this.agreement = ContractorAgreement.accept(version, today);
    }

    /**
     * Ends onboarding. From now on the host may list cars (Listing learns it from {@link HostActivated}).
     */
    public void activate(boolean payoutAccountReady) {
        if (status != HostStatus.ONBOARDING) {
            throw new BusinessRuleViolationException("Only an onboarding host can be activated; host %s is %s"
                    .formatted(id, status.name().toLowerCase()));
        }
        Set<OnboardingItem> missing = missingForActivation(payoutAccountReady);
        if (!missing.isEmpty()) {
            throw new BusinessRuleViolationException("Before hosting, add: " + missing.stream()
                    .map(item -> item.name().toLowerCase().replace('_', ' '))
                    .collect(Collectors.joining(", ")));
        }
        this.status = HostStatus.ACTIVE;
        registerEvent(HostActivated.of(id.value()));
    }

    /**
     * What is still missing before the account can be activated; empty when nothing is.
     *
     * @param payoutAccountReady whether the host's payout account at the payment provider can receive money (asked
     *                           through {@link com.carsharing.hosts.PayoutReadiness})
     */
    /**
     * Whether the host is still onboarding, so the payout account still has to be checked (an active host's
     * response needs no answer from Balances).
     */
    public boolean isOnboarding() {
        return status == HostStatus.ONBOARDING;
    }

    public Set<OnboardingItem> missingForActivation(boolean payoutAccountReady) {
        Set<OnboardingItem> missing = EnumSet.noneOf(OnboardingItem.class);
        if (Objects.isNull(profilePhoto)) {
            missing.add(OnboardingItem.PROFILE_PHOTO);
        }
        if (Objects.isNull(phoneNumber)) {
            missing.add(OnboardingItem.PHONE_NUMBER);
        }
        if (!payoutAccountReady) {
            missing.add(OnboardingItem.PAYOUT_ACCOUNT);
        }
        if (Objects.isNull(agreement) || !agreement.isCurrent()) {
            missing.add(OnboardingItem.CONTRACTOR_AGREEMENT);
        }
        return missing;
    }

    /**
     * Staff suspend the account with a statement of reasons (support v6). Listing delists the host's cars; the host is
     * told why and how to appeal.
     */
    public void suspend(RestrictionReason reason, String statement, UUID staffId, Instant now) {
        ensureOpen();
        restrict(AccountRestriction.decided(RestrictionKind.SUSPENSION, reason, statement, staffId, now),
                HostStatus.SUSPENDED);
        registerEvent(HostSuspended.of(id.value(), reason.name(), restriction.statement(), staffId,
                restriction.appealUntil()));
    }

    /**
     * Staff terminate the account (support v6): an open or suspended account is removed from the platform. Not final:
     * an appeal can reinstate it ({@link #reinstate}).
     */
    public void terminate(RestrictionReason reason, String statement, UUID staffId, Instant now) {
        if (status != HostStatus.ONBOARDING && status != HostStatus.ACTIVE && status != HostStatus.SUSPENDED) {
            throw new BusinessRuleViolationException("Only an open or suspended account can be terminated; "
                    + "host account %s is %s".formatted(id, status.name().toLowerCase()));
        }
        restrict(AccountRestriction.decided(RestrictionKind.TERMINATION, reason, statement, staffId, now),
                HostStatus.TERMINATED);
        registerEvent(HostTerminated.of(id.value(), reason.name(), restriction.statement(), staffId,
                restriction.appealUntil()));
    }

    /**
     * Staff lift the suspension or termination (support v6), usually after an appeal: the account is back where it
     * was (onboarding or active). Cars Listing delisted stay delisted until the host lists them again.
     */
    public void reinstate(UUID staffId, String note) {
        if (!isRestricted()) {
            throw new BusinessRuleViolationException("Host account %s is %s, not suspended or terminated"
                    .formatted(id, status.name().toLowerCase()));
        }
        Guard.notNull(staffId, "staffId");
        Guard.isTrue(Objects.isNull(note) || note.strip().length() <= MAX_REINSTATEMENT_NOTE,
                "The note may have at most %d characters".formatted(MAX_REINSTATEMENT_NOTE));
        this.status = Objects.requireNonNullElse(statusBeforeRestriction, HostStatus.ACTIVE);
        this.statusBeforeRestriction = null;
        this.restriction = null;
        registerEvent(HostReinstated.of(id.value(), staffId, Objects.isNull(note) || note.isBlank() ? null
                : note.strip()));
    }

    /** Suspended or terminated by staff. */
    public boolean isRestricted() {
        return status == HostStatus.SUSPENDED || status == HostStatus.TERMINATED;
    }

    private void restrict(AccountRestriction decision, HostStatus newStatus) {
        if (!isRestricted()) {
            this.statusBeforeRestriction = status;
        }
        this.restriction = decision;
        this.status = newStatus;
    }

    /** The host closes their own account. Listing delists the host's cars. */
    public void close() {
        ensureOpen();
        this.status = HostStatus.CLOSED;
        registerEvent(HostClosed.of(id.value()));
        shareContactDetails();
    }

    /** The host chooses which optional emails they get. */
    public void changeEmailPreferences(EmailPreferences preferences) {
        ensureOpen();
        this.emailPreferences = Guard.notNull(preferences, "emailPreferences");
        shareContactDetails();
    }

    /** The host chooses which optional text messages they get on their verified mobile number. */
    public void changeSmsPreferences(SmsPreferences preferences) {
        ensureOpen();
        this.smsPreferences = Guard.notNull(preferences, "smsPreferences");
        shareContactDetails();
    }

    /**
     * The host changes their name in the app. The application service changes it in Keycloak too, which stays the
     * source of truth (later logins copy it back with {@link #syncProfile}).
     */
    public void changeName(PersonName name) {
        ensureOpen();
        String firstName = this.name.firstName();
        this.name = Guard.notNull(name, "name");
        if (!firstName.equals(name.firstName())) {
            sharePublicProfile();
        }
        shareContactDetails();
    }

    /**
     * The host asks to change their email. Nothing changes until they confirm with the token sent to the new address
     * ({@link #confirmEmailChange}); a new request replaces an earlier one. The caller checked the current password
     * and that no other login uses the address.
     *
     * @param token a fresh random token; only its hash is kept
     */
    public void requestEmailChange(Email newEmail, String token, Instant now) {
        ensureOpen();
        Guard.notNull(newEmail, "newEmail");
        if (newEmail.equals(email)) {
            throw new FieldRuleViolationException("newEmail", "This is already your email");
        }
        this.pendingEmailChange = PendingEmailChange.issue(newEmail, token, now);
        registerEvent(HostEmailChangeRequested.of(id.value(), newEmail.value(), token, email.value(),
                pendingEmailChange.expiresAt()));
    }

    /**
     * The new email the token confirms; checks the token without changing anything (single use: once confirmed the
     * pending change is gone).
     */
    public Email emailConfirmedBy(String token, Instant now) {
        ensureOpen();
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
     * The host proved they own the new address: it becomes the account's email (the application service changes the
     * login in Keycloak in the same step).
     */
    public void confirmEmailChange(String token, Instant now) {
        Email newEmail = emailConfirmedBy(token, now);
        Email oldEmail = this.email;
        this.email = newEmail;
        this.pendingEmailChange = null;
        registerEvent(HostEmailChanged.of(id.value(), oldEmail.value(), newEmail.value()));
        shareContactDetails();
    }

    /** The host drops the pending email change; the link stops working. Nothing to do when none is pending. */
    public void cancelEmailChange() {
        ensureOpen();
        this.pendingEmailChange = null;
    }

    /**
     * The host changed their password (Keycloak keeps it; the account only records that it happened, so the host is
     * told).
     */
    public void passwordChanged() {
        ensureOpen();
        registerEvent(HostPasswordChanged.of(id.value()));
    }

    /** Publishes what other people may see of this host: the first name and the photo thumbnail, nothing else. */
    private void sharePublicProfile() {
        this.publicProfileSharedAt = Instant.now();
        registerEvent(HostPublicProfileChanged.of(id.value(), name.firstName(),
                Objects.isNull(profilePhoto) ? null : profilePhoto.urls().thumbnailUrl()));
    }

    /**
     * Publishes the host's whole contact as it is now ({@link HostContactDetailsChanged}), so the modules that keep a
     * copy (Notifications, Messaging, Reviews, Damage claims, Support) stay in step without asking Hosts.
     */
    private void shareContactDetails() {
        registerEvent(HostContactDetailsChanged.of(id.value(), email.value(), name.firstName(), name.lastName(),
                emailPreferences.tripUpdates(), emailPreferences.tipsAndOffers(),
                Objects.isNull(phoneNumber) ? null : phoneNumber.value(),
                Objects.requireNonNullElse(smsPreferences, SmsPreferences.defaults()).tripUpdates(),
                status == HostStatus.CLOSED));
    }

    /** Onboarding and active hosts can still change things; suspended and closed ones cannot. */
    private void ensureOpen() {
        if (status != HostStatus.ONBOARDING && status != HostStatus.ACTIVE) {
            throw new BusinessRuleViolationException("Host account %s is %s".formatted(id,
                    status.name().toLowerCase()));
        }
    }
}
