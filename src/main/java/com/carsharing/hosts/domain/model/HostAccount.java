package com.carsharing.hosts.domain.model;

import com.carsharing.hosts.domain.enums.HostStatus;
import com.carsharing.hosts.domain.enums.OnboardingItem;
import com.carsharing.hosts.events.HostActivated;
import com.carsharing.hosts.events.HostClosed;
import com.carsharing.hosts.events.HostEmailChangeRequested;
import com.carsharing.hosts.events.HostEmailChanged;
import com.carsharing.hosts.events.HostPasswordChanged;
import com.carsharing.hosts.events.HostPublicProfileChanged;
import com.carsharing.hosts.events.HostRegistered;
import com.carsharing.hosts.events.HostSuspended;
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
        return host;
    }

    /**
     * Later logins: copies the name and email the host keeps in Keycloak. Allowed in any status, because Keycloak is
     * the source of truth for both.
     */
    public void syncProfile(PersonName name, Email email) {
        String firstName = this.name.firstName();
        this.name = Guard.notNull(name, "name");
        this.email = Guard.notNull(email, "email");
        if (!firstName.equals(name.firstName())) {
            sharePublicProfile();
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

    /** The host chooses which optional emails they get. */
    public void changeEmailPreferences(EmailPreferences preferences) {
        ensureOpen();
        this.emailPreferences = Guard.notNull(preferences, "emailPreferences");
    }

    /** The host chooses which optional text messages they get on their verified mobile number. */
    public void changeSmsPreferences(SmsPreferences preferences) {
        ensureOpen();
        this.smsPreferences = Guard.notNull(preferences, "smsPreferences");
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

    /** Onboarding and active hosts can still change things; suspended and closed ones cannot. */
    private void ensureOpen() {
        if (status != HostStatus.ONBOARDING && status != HostStatus.ACTIVE) {
            throw new BusinessRuleViolationException("Host account %s is %s".formatted(id,
                    status.name().toLowerCase()));
        }
    }
}
