package com.carsharing.claims.domain.model;

import com.carsharing.claims.domain.enums.AnswerKind;
import com.carsharing.claims.domain.enums.ClaimStatus;
import com.carsharing.claims.domain.enums.DecisionOutcome;
import com.carsharing.claims.domain.enums.DecisionReason;
import com.carsharing.claims.domain.enums.EntryAuthor;
import com.carsharing.claims.domain.enums.EntryKind;
import com.carsharing.claims.domain.enums.Party;
import com.carsharing.claims.events.DamageClaimAnswered;
import com.carsharing.claims.events.DamageClaimDecided;
import com.carsharing.claims.events.DamageClaimFiled;
import com.carsharing.claims.events.DamageClaimWithdrawn;
import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.FieldRuleViolationException;
import com.carsharing.shared.domain.ForbiddenOperationException;
import com.carsharing.shared.domain.Guard;
import com.carsharing.shared.domain.Money;
import jakarta.persistence.AttributeOverride;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Embedded;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;
import org.hibernate.envers.NotAudited;
import org.hibernate.type.SqlTypes;

/**
 * Aggregate root: a host's claim for the cost of repairing damage after one trip (support v6, slice 3). The host files
 * it with what was damaged, an estimate per item, their photos and the damage the renter reported at return; the
 * renter accepts it (final) or disputes it; disputed claims, and claims the renter didn't answer in time, go to our
 * team, who approve all of it, part of it or nothing. The host may withdraw it until then.
 * <p>
 * Its {@link ClaimEntry} timeline is part of the aggregate: every step adds an entry, numbered here. Never deleted;
 * a withdrawn or decided claim keeps its row, and every version is in {@code damage_claims_aud}. Also the persisted
 * model (table {@code claims.damage_claims}).
 */
@Entity
@Table(name = "damage_claims", schema = "claims")
@Audited
@AuditTable(value = "damage_claims_aud", schema = "claims")
@SQLDelete(sql = "UPDATE claims.damage_claims SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class DamageClaim extends BaseAggregateRoot {

    public static final int MAX_ITEMS = 10;
    public static final int MIN_DISPUTE_COMMENT = 10;
    public static final int MIN_DECISION_NOTE = 10;
    public static final BigDecimal MAX_CLAIM = new BigDecimal("50000.00");

    private static final Set<ClaimStatus> OPEN_FOR_COMMENTS = EnumSet.of(ClaimStatus.FILED, ClaimStatus.IN_REVIEW);
    private static final Set<ClaimStatus> WITHDRAWABLE = EnumSet.of(ClaimStatus.FILED, ClaimStatus.IN_REVIEW);

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private ClaimId id;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "booking_id"))
    private BookingId bookingId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "listing_id"))
    private ListingId listingId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "host_id"))
    private HostId hostId;

    @Embedded
    @AttributeOverride(name = "value", column = @Column(name = "renter_id"))
    private RenterId renterId;

    /** The car as the renter booked it; {@code null} on old bookings. */
    private String carName;

    /** How the host and the renter are named on the claim ("Ana P."), as they were when it was filed. */
    private String hostName;

    private String renterName;

    private LocalDate tripStartDate;

    /** The return day. */
    private LocalDate tripEndDate;

    @Enumerated(EnumType.STRING)
    private ClaimStatus status;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "items", columnDefinition = "jsonb")
    private List<ClaimItem> items;

    /** Copies of the trip's damage the items point at, as reported in the inspections when the claim was filed. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "damages", columnDefinition = "jsonb")
    private List<ReportedDamage> damages;

    /** The sum of the items' estimates. */
    @Embedded
    @AttributeOverride(name = "amount", column = @Column(name = "claimed_amount"))
    @AttributeOverride(name = "currency", column = @Column(name = "claimed_currency"))
    private Money claimed;

    private Instant filedAt;

    /** Until when the renter may answer; then the claim goes to our team. */
    private Instant answerDueAt;

    @Embedded
    @AttributeOverride(name = "answer", column = @Column(name = "answer"))
    @AttributeOverride(name = "comment", column = @Column(name = "answer_comment"))
    @AttributeOverride(name = "answeredAt", column = @Column(name = "answered_at"))
    private RenterAnswer renterAnswer;

    /** When the claim went to our team (disputed, or not answered in time). */
    private Instant inReviewSince;

    @Embedded
    @AttributeOverride(name = "outcome", column = @Column(name = "decision_outcome"))
    @AttributeOverride(name = "approved.amount", column = @Column(name = "decision_approved_amount"))
    @AttributeOverride(name = "approved.currency", column = @Column(name = "decision_approved_currency"))
    @AttributeOverride(name = "reason", column = @Column(name = "decision_reason"))
    @AttributeOverride(name = "note", column = @Column(name = "decision_note"))
    @AttributeOverride(name = "decidedBy", column = @Column(name = "decision_decided_by"))
    @AttributeOverride(name = "decidedByName", column = @Column(name = "decision_decided_by_name"))
    @AttributeOverride(name = "decidedAt", column = @Column(name = "decision_decided_at"))
    private Decision decision;

    private Instant withdrawnAt;

    /** The latest entry's time: lists are sorted by it, and it bumps the claim's version with each new entry. */
    private Instant lastActivityAt;

    /** How many entries the timeline has: the next entry's sequence is one more. */
    private int entryCount;

    /**
     * The timeline. Each entry writes its own {@code claim_id}, so the join column is read-only here. Not audited on
     * the claim: every entry has its own history in {@code claim_entries_aud}.
     */
    @OneToMany(cascade = {CascadeType.PERSIST, CascadeType.MERGE}, fetch = FetchType.EAGER)
    @JoinColumn(name = "claim_id", insertable = false, updatable = false)
    @OrderBy("sequence")
    @NotAudited
    private List<ClaimEntry> entries;

    private DamageClaim(ClaimId id, Trip trip, String hostName, String renterName, List<ClaimItem> items,
                        List<ReportedDamage> damages, Money claimed, Instant filedAt, Instant answerDueAt) {
        this.id = Guard.notNull(id, "id");
        this.bookingId = trip.bookingId();
        this.listingId = trip.listingId();
        this.hostId = trip.hostId();
        this.renterId = trip.renterId();
        this.carName = trip.carName();
        this.hostName = Guard.notBlank(hostName, "hostName");
        this.renterName = Guard.notBlank(renterName, "renterName");
        this.tripStartDate = trip.startDate();
        this.tripEndDate = trip.endDate();
        this.status = ClaimStatus.FILED;
        this.items = List.copyOf(items);
        this.damages = List.copyOf(damages);
        this.claimed = claimed;
        this.filedAt = filedAt;
        this.answerDueAt = answerDueAt;
        this.lastActivityAt = filedAt;
        this.entries = new ArrayList<>();
    }

    /**
     * The trip's host files a claim (plan section 6): only for a completed trip of theirs, within the filing window,
     * 1 to {@value #MAX_ITEMS} items totalling at most {@code MAX_CLAIM}; linked damage must be damage the renter
     * reported at this trip's return (damage found at pick-up was there before), and the photos the host's own images
     * that Media didn't refuse. One claim per trip is checked by the caller against the repository.
     *
     * @param tripDamage  the damage reported in the trip's inspections, as Trip inspections answers now
     * @param knownImages Media's answers about the photos' images that arrived so far; an image without one is still
     *                    being processed and is accepted (it shows as processing until Media answers)
     */
    public static DamageClaim file(Trip trip, HostId filer, String hostName, String renterName, List<ClaimItem> items,
                                   List<ReportedDamage> tripDamage, Collection<ClaimPhoto> knownImages,
                                   String currency, ClaimRules rules, Instant now) {
        Guard.notNull(trip, "trip");
        Guard.notNull(now, "now");
        trip.ensureClaimableBy(filer, now, rules.filingWindow(), rules.zone());
        if (Objects.isNull(items) || items.isEmpty() || items.size() > MAX_ITEMS) {
            throw new FieldRuleViolationException("items", "Claim 1 to " + MAX_ITEMS + " items");
        }
        Map<UUID, ReportedDamage> damageById = tripDamage.stream()
                .collect(Collectors.toMap(ReportedDamage::damageId, Function.identity(), (first, second) -> first));
        List<ReportedDamage> linked = new ArrayList<>();
        for (ClaimItem item : items) {
            for (UUID damageId : item.damageIds()) {
                ReportedDamage damage = damageById.get(damageId);
                if (Objects.isNull(damage)) {
                    throw new FieldRuleViolationException("damageIds",
                            "Link only damage reported in this trip's inspections");
                }
                if (!damage.foundAtReturn()) {
                    throw new FieldRuleViolationException("damageIds",
                            "Damage found at pick-up was there before the trip and can't be claimed");
                }
                if (!linked.contains(damage)) {
                    linked.add(damage);
                }
            }
        }
        Map<UUID, ClaimPhoto> imageById = knownImages.stream()
                .collect(Collectors.toMap(image -> image.getId().value(), Function.identity(),
                        (first, second) -> first));
        items.stream().flatMap(item -> item.photoIds().stream())
                .map(imageById::get)
                .filter(Objects::nonNull)
                .filter(image -> !image.usableBy(filer))
                .findFirst()
                .ifPresent(image -> {
                    throw new FieldRuleViolationException("photoIds",
                            "Attach only your own photos that were accepted");
                });
        BigDecimal total = items.stream().map(ClaimItem::estimate).reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.compareTo(MAX_CLAIM) > 0) {
            throw new FieldRuleViolationException("items", "A claim can be at most " + MAX_CLAIM.toPlainString());
        }
        DamageClaim claim = new DamageClaim(new ClaimId(UUID.randomUUID()), trip, hostName, renterName, items, linked,
                Money.of(total, currency), now, now.plus(rules.answerWindow()));
        claim.addEntry(EntryAuthor.HOST, filer.value(), hostName, EntryKind.FILED, null, false, now);
        claim.registerEvent(DamageClaimFiled.of(claim.id.value(), claim.bookingId.value(), claim.listingId.value(),
                claim.hostId.value(), claim.renterId.value(), claim.carName, hostName, total, claim.claimed.currency(),
                claim.answerDueAt));
        return claim;
    }

    // --- Renter ---------------------------------------------------------------------------------------------------

    /**
     * The renter accepts the claim (final; settlement is arranged by support) or disputes it with a reason (our team
     * decides). Once, while the claim waits for them and before the answer window ends.
     */
    public void answer(RenterId renter, boolean accept, String comment, Instant now) {
        ensureRenter(renter);
        if (status != ClaimStatus.FILED) {
            throw new BusinessRuleViolationException("This claim no longer waits for your answer");
        }
        if (!now.isBefore(answerDueAt)) {
            throw new BusinessRuleViolationException("The time to answer has passed: our team is reviewing the claim");
        }
        String clean = clean(comment);
        if (!accept && (Objects.isNull(clean) || clean.length() < MIN_DISPUTE_COMMENT)) {
            throw new FieldRuleViolationException("comment",
                    "Tell us why you dispute the claim, in at least " + MIN_DISPUTE_COMMENT + " characters");
        }
        ensureLength("comment", clean);
        AnswerKind kind = accept ? AnswerKind.ACCEPTED : AnswerKind.DISPUTED;
        this.renterAnswer = new RenterAnswer(kind, clean, now);
        if (accept) {
            this.status = ClaimStatus.ACCEPTED;
        } else {
            this.status = ClaimStatus.IN_REVIEW;
            this.inReviewSince = now;
        }
        addEntry(EntryAuthor.RENTER, renter.value(), renterName, accept ? EntryKind.ACCEPTED : EntryKind.DISPUTED,
                clean, false, now);
        registerEvent(DamageClaimAnswered.of(id.value(), bookingId.value(), hostId.value(), renterId.value(), carName,
                renterName, kind.name(), claimed.amount(), claimed.currency()));
    }

    /**
     * The answer window ended without an answer: the claim goes to our team ({@code ClaimDeadlineJob}). Does nothing
     * for a claim that no longer waits or whose window is still open, so a repeated run is harmless.
     *
     * @return whether the claim went to review now
     */
    public boolean answerWindowPassed(Instant now) {
        if (status != ClaimStatus.FILED || now.isBefore(answerDueAt)) {
            return false;
        }
        this.status = ClaimStatus.IN_REVIEW;
        this.inReviewSince = now;
        addEntry(EntryAuthor.SYSTEM, null, null, EntryKind.NO_ANSWER, null, false, now);
        registerEvent(DamageClaimAnswered.of(id.value(), bookingId.value(), hostId.value(), renterId.value(), carName,
                renterName, "NO_ANSWER", claimed.amount(), claimed.currency()));
        return true;
    }

    // --- Host and renter ------------------------------------------------------------------------------------------

    /** The host or the renter adds to the timeline while the claim is still open (waiting for the renter or for us). */
    public void comment(Party party, UUID accountId, String text, Instant now) {
        ensureParticipant(party, accountId);
        if (party == Party.STAFF) {
            throw new ForbiddenOperationException("Staff add notes, not comments");
        }
        if (!OPEN_FOR_COMMENTS.contains(status)) {
            throw new BusinessRuleViolationException("This claim is closed for comments");
        }
        String clean = requiredText(text);
        addEntry(party == Party.HOST ? EntryAuthor.HOST : EntryAuthor.RENTER, accountId,
                party == Party.HOST ? hostName : renterName, EntryKind.COMMENT, clean, false, now);
    }

    /** The host takes the claim back, until our team decided it. */
    public void withdraw(HostId host, Instant now) {
        ensureHost(host);
        if (!WITHDRAWABLE.contains(status)) {
            throw new BusinessRuleViolationException("This claim can no longer be withdrawn");
        }
        this.status = ClaimStatus.WITHDRAWN;
        this.withdrawnAt = now;
        addEntry(EntryAuthor.HOST, host.value(), hostName, EntryKind.WITHDRAWN, null, false, now);
        registerEvent(DamageClaimWithdrawn.of(id.value(), bookingId.value(), hostId.value(), renterId.value(),
                carName));
    }

    // --- Staff ----------------------------------------------------------------------------------------------------

    /**
     * Our team decides a claim under review: the amount the renter owes, from 0 (denied) to everything claimed
     * (approved), why, and a note both sides read. Final.
     */
    public void decide(UUID staffId, String staffName, BigDecimal approvedAmount, DecisionReason reason, String note,
                       Instant now) {
        if (status != ClaimStatus.IN_REVIEW) {
            throw new BusinessRuleViolationException("Only a claim under review can be decided");
        }
        Guard.notNull(staffId, "staffId");
        if (Objects.isNull(approvedAmount) || approvedAmount.signum() < 0
                || approvedAmount.compareTo(claimed.amount()) > 0 || approvedAmount.stripTrailingZeros().scale() > 2) {
            throw new FieldRuleViolationException("approvedAmount",
                    "Approve from 0 to " + claimed.amount().toPlainString() + ", in cents at most");
        }
        Guard.notNull(reason, "reason");
        String clean = clean(note);
        if (Objects.isNull(clean) || clean.length() < MIN_DECISION_NOTE) {
            throw new FieldRuleViolationException("note",
                    "Explain the decision to both sides in at least " + MIN_DECISION_NOTE + " characters");
        }
        ensureLength("note", clean);
        Money approved = Money.of(approvedAmount, claimed.currency());
        DecisionOutcome outcome = approved.amount().signum() == 0
                ? DecisionOutcome.DENIED
                : approved.amount().compareTo(claimed.amount()) == 0
                ? DecisionOutcome.APPROVED
                : DecisionOutcome.PARTLY_APPROVED;
        this.decision = new Decision(outcome, approved, reason, clean, staffId, staffName, now);
        this.status = switch (outcome) {
            case APPROVED -> ClaimStatus.APPROVED;
            case PARTLY_APPROVED -> ClaimStatus.PARTLY_APPROVED;
            case DENIED -> ClaimStatus.DENIED;
        };
        addEntry(EntryAuthor.STAFF, staffId, staffName, EntryKind.DECIDED, clean, false, now);
        registerEvent(DamageClaimDecided.of(id.value(), bookingId.value(), hostId.value(), renterId.value(), carName,
                outcome.name(), approved.amount(), claimed.amount(), claimed.currency(), reason.name(), clean));
    }

    /**
     * A staff note on the timeline, at any time (also after a decision, for the settlement); never shown to either
     * side.
     */
    public void note(UUID staffId, String staffName, String text, Instant now) {
        Guard.notNull(staffId, "staffId");
        addEntry(EntryAuthor.STAFF, staffId, staffName, EntryKind.NOTE, requiredText(text), true, now);
    }

    // --- Reading --------------------------------------------------------------------------------------------------

    /** Hosts and renters see only their own claims; staff see every claim. */
    public void ensureParticipant(Party party, UUID accountId) {
        boolean allowed = switch (party) {
            case HOST -> hostId.value().equals(accountId);
            case RENTER -> renterId.value().equals(accountId);
            case STAFF -> true;
        };
        if (!allowed) {
            throw new ForbiddenOperationException("Only the host and the renter of the trip can see claim " + id);
        }
    }

    /** The timeline as this side may read it: staff notes only for staff. */
    public List<ClaimEntry> entriesSeenBy(Party party) {
        return entries.stream().filter(entry -> party == Party.STAFF || !entry.isInternal()).toList();
    }

    public boolean canAnswer(Party party, Instant now) {
        return party == Party.RENTER && status == ClaimStatus.FILED && now.isBefore(answerDueAt);
    }

    public boolean canComment(Party party) {
        return party != Party.STAFF && OPEN_FOR_COMMENTS.contains(status);
    }

    public boolean canWithdraw(Party party) {
        return party == Party.HOST && WITHDRAWABLE.contains(status);
    }

    public boolean canDecide(Party party) {
        return party == Party.STAFF && status == ClaimStatus.IN_REVIEW;
    }

    /** Accepted or decided: the claim's outcome stands (settlement is arranged by support for now). */
    public boolean isSettled() {
        return status == ClaimStatus.ACCEPTED || Objects.nonNull(decision);
    }

    /** What the renter owes: everything claimed once they accepted, the approved amount once decided. */
    public Optional<Money> owed() {
        if (status == ClaimStatus.ACCEPTED) {
            return Optional.of(claimed);
        }
        return Optional.ofNullable(decision).map(Decision::approved);
    }

    /** Every photo id of every item, to look up how they show. */
    public Set<UUID> photoIds() {
        return items.stream().flatMap(item -> item.photoIds().stream()).collect(Collectors.toSet());
    }

    /** How a photo of the claim shows, given Media's answers known so far. */
    public ShownPhoto photoAsShown(UUID imageId, Map<UUID, ClaimPhoto> knownImages) {
        ClaimPhoto image = knownImages.get(imageId);
        return Objects.isNull(image) ? ShownPhoto.processing(imageId) : image.shownFor(hostId);
    }

    public Optional<ReportedDamage> damage(UUID damageId) {
        return damages.stream().filter(damage -> damage.damageId().equals(damageId)).findFirst();
    }

    public List<ClaimItem> getItems() {
        return List.copyOf(items);
    }

    public List<ReportedDamage> getDamages() {
        return List.copyOf(damages);
    }

    public List<ClaimEntry> getEntries() {
        return List.copyOf(entries);
    }

    // --- Internals ------------------------------------------------------------------------------------------------

    private void addEntry(EntryAuthor author, UUID authorId, String authorName, EntryKind kind, String text,
                          boolean internal, Instant now) {
        this.entryCount++;
        entries.add(new ClaimEntry(id, entryCount, author, authorId, authorName, kind, text, internal,
                Guard.notNull(now, "now")));
        this.lastActivityAt = now;
    }

    private void ensureHost(HostId host) {
        if (!hostId.equals(host)) {
            throw new ForbiddenOperationException("Only the host who filed claim " + id + " can do this");
        }
    }

    private void ensureRenter(RenterId renter) {
        if (!renterId.equals(renter)) {
            throw new ForbiddenOperationException("Only the renter of the trip can answer claim " + id);
        }
    }

    private static String requiredText(String text) {
        String clean = clean(text);
        if (Objects.isNull(clean)) {
            throw new FieldRuleViolationException("text", "Write something");
        }
        ensureLength("text", clean);
        return clean;
    }

    private static void ensureLength(String field, String text) {
        if (Objects.nonNull(text) && text.length() > ClaimEntry.MAX_TEXT) {
            throw new FieldRuleViolationException(field, "Keep it under " + ClaimEntry.MAX_TEXT + " characters");
        }
    }

    private static String clean(String text) {
        return Objects.isNull(text) || text.isBlank() ? null : text.strip();
    }
}
