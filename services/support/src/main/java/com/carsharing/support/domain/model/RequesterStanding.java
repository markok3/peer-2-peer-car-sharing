package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.Guard;
import com.carsharing.support.domain.enums.CaseTopic;
import com.carsharing.support.domain.enums.RequesterAccountState;
import com.carsharing.support.domain.enums.RequesterKind;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Table;
import java.time.Instant;
import java.time.Period;
import java.time.ZoneOffset;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Aggregate root (support v6): Support's local copy of whether an account is restricted, filled only from Renters' and
 * Hosts' events ({@code ...Suspended}, {@code ...Terminated}, {@code ...Reinstated}, {@code ...Closed}). It decides what
 * the account may still ask support:
 * <ul>
 *   <li>a closed account (closed by its owner) opens no case;</li>
 *   <li>a terminated account opens only an appeal;</li>
 *   <li>an appeal needs a suspension or termination and is open until {@code appealUntil} (EU DSA Article 20);</li>
 *   <li>the staff member who took the decision ({@code restrictedBy}) never handles the appeal (the case checks it).</li>
 * </ul>
 * Later events win ({@code changedAt}): an older or repeated event changes nothing. No row means the account is in good
 * standing.
 * <p>
 * Also the persisted model (table {@code support.requester_standings}).
 */
@Entity
@Table(name = "requester_standings", schema = "support")
@Audited
@AuditTable(value = "requester_standings_aud", schema = "support")
@SQLDelete(sql = "UPDATE support.requester_standings SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class RequesterStanding extends BaseAggregateRoot {

    /** Events from before support v6 carry no appeal deadline: the decision's time plus this. */
    public static final Period DEFAULT_APPEAL_PERIOD = Period.ofMonths(6);

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private StandingId id;

    @Enumerated(EnumType.STRING)
    private RequesterKind requesterKind;

    private UUID accountId;

    /** {@code null}: in good standing (reinstated). */
    @Enumerated(EnumType.STRING)
    private RequesterAccountState state;

    /** The staff member who suspended or terminated the account; {@code null} for older events and closures. */
    private UUID restrictedBy;

    private Instant appealUntil;

    private Instant changedAt;

    /**
     * Support's copy of the account's name and email (migration step 0b), from the owners' snapshot events
     * ({@code RenterContactDetailsChanged}, {@code HostContactDetailsChanged}); {@code null} until the first arrives.
     */
    private String firstName;

    private String lastName;

    private String email;

    /** When the owner published the contact kept here; kept apart from {@link #changedAt}, the standing's own clock. */
    private Instant contactChangedAt;

    private RequesterStanding(RequesterKind kind, UUID accountId) {
        this.id = StandingId.of(kind, accountId);
        this.requesterKind = kind;
        this.accountId = Guard.notNull(accountId, "accountId");
    }

    public static RequesterStanding of(RequesterKind kind, UUID accountId) {
        return new RequesterStanding(kind, accountId);
    }

    /** Staff suspended or terminated the account; returns whether anything changed. */
    public boolean restricted(RequesterAccountState newState, UUID decidedBy, Instant appealDeadline, Instant at) {
        Guard.isTrue(newState == RequesterAccountState.SUSPENDED || newState == RequesterAccountState.TERMINATED,
                "A restriction is a suspension or a termination");
        if (isOlder(at)) {
            return false;
        }
        this.state = newState;
        this.restrictedBy = decidedBy;
        this.appealUntil = Objects.requireNonNullElseGet(appealDeadline,
                () -> at.atOffset(ZoneOffset.UTC).plus(DEFAULT_APPEAL_PERIOD).toInstant());
        this.changedAt = at;
        return true;
    }

    /** The owner closed the account. Final: no case can be opened any more. */
    public boolean closed(Instant at) {
        if (isOlder(at)) {
            return false;
        }
        this.state = RequesterAccountState.CLOSED;
        this.restrictedBy = null;
        this.appealUntil = null;
        this.changedAt = at;
        return true;
    }

    /** Staff lifted the restriction: back in good standing. */
    public boolean reinstated(Instant at) {
        if (isOlder(at)) {
            return false;
        }
        this.state = null;
        this.restrictedBy = null;
        this.appealUntil = null;
        this.changedAt = at;
        return true;
    }

    /** A newer snapshot of the account's contact; an older or repeated one changes nothing. */
    public boolean contactChanged(String newFirstName, String newLastName, String newEmail, Instant at) {
        Guard.notNull(at, "at");
        if (Objects.nonNull(contactChangedAt) && !at.isAfter(contactChangedAt)) {
            return false;
        }
        this.firstName = newFirstName;
        this.lastName = newLastName;
        this.email = newEmail;
        this.contactChangedAt = at;
        return true;
    }

    /** The full name ("Ana Petrova"), the email when the account has no name; empty before the first snapshot. */
    public Optional<String> displayName() {
        if (Objects.isNull(contactChangedAt)) {
            return Optional.empty();
        }
        String name = Stream.of(firstName, lastName).filter(Objects::nonNull).filter(part -> !part.isBlank())
                .map(String::strip).collect(Collectors.joining(" "));
        return Optional.of(name.isBlank() ? Objects.requireNonNullElse(email, "Unknown") : name);
    }

    public boolean isRestricted() {
        return state == RequesterAccountState.SUSPENDED || state == RequesterAccountState.TERMINATED;
    }

    /**
     * Throws unless an account in this standing ({@code standing} empty: good standing) may open a case on this topic
     * now.
     */
    public static void ensureMayOpen(Optional<RequesterStanding> standing, CaseTopic topic, Instant now) {
        Optional<RequesterAccountState> state = standing.map(RequesterStanding::getState);
        if (state.filter(s -> s == RequesterAccountState.CLOSED).isPresent()) {
            throw new BusinessRuleViolationException("This account is closed");
        }
        boolean restricted = standing.filter(RequesterStanding::isRestricted).isPresent();
        if (topic == CaseTopic.APPEAL) {
            if (!restricted) {
                throw new BusinessRuleViolationException("Your account isn't suspended or closed by our team, so "
                        + "there is nothing to appeal");
            }
            Instant deadline = standing.get().appealUntil;
            if (Objects.nonNull(deadline) && now.isAfter(deadline)) {
                throw new BusinessRuleViolationException("The time to appeal this decision has passed");
            }
            return;
        }
        if (state.filter(s -> s == RequesterAccountState.TERMINATED).isPresent()) {
            throw new BusinessRuleViolationException("Your account was closed by our team: you can only appeal");
        }
    }

    private boolean isOlder(Instant at) {
        Guard.notNull(at, "at");
        return Objects.nonNull(changedAt) && !at.isAfter(changedAt);
    }
}
