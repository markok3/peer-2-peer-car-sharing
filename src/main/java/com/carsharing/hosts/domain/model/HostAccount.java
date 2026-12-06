package com.carsharing.hosts.domain.model;

import com.carsharing.hosts.domain.enums.HostStatus;
import com.carsharing.hosts.events.HostActivated;
import com.carsharing.hosts.events.HostClosed;
import com.carsharing.hosts.events.HostRegistered;
import com.carsharing.hosts.events.HostSuspended;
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
import org.hibernate.envers.Audited;

/**
 * Aggregate root: the account of a person who lists cars, as an independent contractor of the platform.
 * <p>
 * Opened on the first login of a user of the Keycloak realm {@code hosts}; the id is that user's {@code sub}.
 * Keycloak owns the credentials, the name and the email: they are copied here on every login.
 * A new host is {@code ONBOARDING}; it becomes {@code ACTIVE} (and may list cars) once it has a payout account and
 * has accepted the current contractor agreement. A host account never books cars; renters have their own logins.
 * <p>
 * Also the persisted model (table {@code hosts.host_accounts}).
 */
@Entity
@Table(name = "host_accounts", schema = "hosts")
@Audited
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

    /** Sets or replaces where earnings are paid. */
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
        if (Objects.isNull(payoutAccount)) {
            throw new BusinessRuleViolationException("A payout account is required before hosting");
        }
        if (Objects.isNull(agreement) || !agreement.isCurrent()) {
            throw new BusinessRuleViolationException(
                    "The current contractor agreement must be accepted before hosting");
        }
        this.status = HostStatus.ACTIVE;
        registerEvent(HostActivated.of(id.value()));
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
