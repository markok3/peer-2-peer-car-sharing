package com.carsharing.support.domain.model;

import com.carsharing.shared.domain.BaseAggregateRoot;
import com.carsharing.shared.domain.BusinessRuleViolationException;
import com.carsharing.shared.domain.ForbiddenOperationException;
import com.carsharing.shared.domain.Guard;
import com.carsharing.support.domain.enums.CaseOrigin;
import com.carsharing.support.domain.enums.CasePriority;
import com.carsharing.support.domain.enums.CaseStatus;
import com.carsharing.support.domain.enums.CaseTopic;
import com.carsharing.support.domain.enums.ClaimCaseStage;
import com.carsharing.support.domain.enums.EntryAuthor;
import com.carsharing.support.domain.enums.EntryVisibility;
import com.carsharing.support.domain.enums.RequesterAccountState;
import com.carsharing.support.domain.enums.RequesterKind;
import com.carsharing.support.domain.exception.SupportCaseNotFoundException;
import com.carsharing.support.events.SupportCaseOpened;
import com.carsharing.support.events.SupportCaseSolved;
import com.carsharing.support.events.SupportReplyOverdue;
import com.carsharing.support.events.SupportReplyPosted;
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
import java.util.Locale;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.SQLDelete;
import org.hibernate.annotations.SQLRestriction;
import org.hibernate.envers.AuditTable;
import org.hibernate.envers.Audited;

/**
 * Aggregate root: one matter support handles for a renter or a host (docs/support/support-system-v2-plan-in-app-messaging.md).
 * <p>
 * Rules:
 * <ul>
 *   <li>A requester has at most {@value #MAX_ACTIVE_PER_REQUESTER} cases not yet solved; a case's trip must be their
 *       own; payouts and listings are hosts' topics.</li>
 *   <li>The priority comes from {@link PriorityRules}; staff may change it. While the requester waits for support,
 *       the reply is due by {@link SlaPolicy} ({@link #replyDueAt}); a public reply stops the clock, the requester's
 *       next message starts it again.</li>
 *   <li>The requester's message reopens a pending or solved case. A closed case never changes: writing again means a
 *       new case.</li>
 *   <li>Internal cases (opened by the system) are staff only: never shown to the requester, no public replies; a
 *       note answers them.</li>
 *   <li>When the requester's account is closed, staff only add notes, and a case waiting for the requester is solved
 *       ({@link #requesterAccountChanged}). Late replies on urgent and high cases are reported once per due time
 *       ({@link #reportOverdue}); the trip-day rule raises a trip case's priority as the trip nears, never over a
 *       staff choice ({@link #raisePriorityForTrip}).</li>
 *   <li>The requester rates the help once it is solved (and may change the rating until it is closed).</li>
 * </ul>
 * The case numbers its entries ({@link CaseEntry}, their own aggregate); posting saves both (documented exception,
 * like Messaging's conversation and messages).
 * <p>
 * Also the persisted model (table {@code support.cases}).
 */
@Entity
@Table(name = "cases", schema = "support")
@Audited
@AuditTable(value = "cases_aud", schema = "support")
@SQLDelete(sql = "UPDATE support.cases SET deleted = true, deleted_at = now() WHERE id = ? AND version = ?")
@SQLRestriction("deleted = false")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED) // for JPA only
public class SupportCase extends BaseAggregateRoot {

    public static final int MAX_ACTIVE_PER_REQUESTER = 5;
    public static final int MIN_SUBJECT = 3;
    public static final int MAX_SUBJECT = 120;
    public static final int MAX_PREVIEW = 200;

    private static final Set<CaseStatus> AGENT_SETS = EnumSet.of(CaseStatus.OPEN, CaseStatus.PENDING,
            CaseStatus.ON_HOLD, CaseStatus.SOLVED);

    /** Late replies on these priorities are reported ({@link #reportOverdue}); the others only show in the queues. */
    public static final Set<CasePriority> OVERDUE_REPORTED = EnumSet.of(CasePriority.URGENT, CasePriority.HIGH);

    @EmbeddedId
    @AttributeOverride(name = "value", column = @Column(name = "id"))
    private SupportCaseId id;

    @Embedded
    @AttributeOverride(name = "kind", column = @Column(name = "requester_kind"))
    @AttributeOverride(name = "accountId", column = @Column(name = "requester_id"))
    @AttributeOverride(name = "displayName", column = @Column(name = "requester_name"))
    private Requester requester;

    @Enumerated(EnumType.STRING)
    private CaseTopic topic;

    private String subject;

    /** The trip the case is about, as it was when the case was opened; {@code null} when none. */
    @Embedded
    @AttributeOverride(name = "bookingId", column = @Column(name = "trip_booking_id"))
    @AttributeOverride(name = "carName", column = @Column(name = "trip_car_name"))
    @AttributeOverride(name = "startDate", column = @Column(name = "trip_start_date"))
    @AttributeOverride(name = "endDate", column = @Column(name = "trip_end_date"))
    @AttributeOverride(name = "status", column = @Column(name = "trip_status"))
    private CaseTrip trip;

    /** The car the case is about, as Listing named it when the case was opened (support v6); {@code null} when none. */
    @Embedded
    @AttributeOverride(name = "listingId", column = @Column(name = "listing_id"))
    @AttributeOverride(name = "carName", column = @Column(name = "listing_car_name"))
    private CaseListing listing;

    @Enumerated(EnumType.STRING)
    private CaseOrigin origin;

    /** Staff only: opened by the system; the requester never sees it. */
    private boolean internal;

    /** The other module's event a system case came from (unique), so a redelivered event opens nothing twice. */
    private UUID sourceEventId;

    @Enumerated(EnumType.STRING)
    private CasePriority priority;

    @Enumerated(EnumType.STRING)
    private CaseStatus status;

    private Instant statusChangedAt;

    /** The agent working the case; {@code null} while unassigned. */
    @Embedded
    @AttributeOverride(name = "agentId", column = @Column(name = "assignee_id"))
    @AttributeOverride(name = "name", column = @Column(name = "assignee_name"))
    private Assignee assignee;

    private Instant openedAt;

    /** The sequence of the newest entry; 0 while there is none. */
    private long lastSequence;

    /** The newest entry the requester can see. */
    private long lastPublicSequence;

    /** The newest public reply of an agent: the requester has unread news while it is after their read marker. */
    private long lastAgentReplySequence;

    private long requesterLastReadSequence;

    /** The newest public entry, for lists. */
    private String lastPreview;

    @Enumerated(EnumType.STRING)
    private EntryAuthor lastAuthor;

    private Instant lastActivityAt;

    /** Since when the requester has been waiting for support; {@code null} while nobody waits. */
    private Instant awaitingReplySince;

    /** When support's reply is due (SLA); {@code null} while nobody waits. */
    private Instant replyDueAt;

    private Instant firstRepliedAt;

    private Instant solvedAt;

    private Instant closedAt;

    @Embedded
    private Satisfaction satisfaction;

    /** The reply due time already reported as overdue ({@link SupportReplyOverdue}): each due time once. */
    private Instant overdueReportedFor;

    /** Staff chose the priority; the trip-day rule no longer raises it. */
    private boolean prioritySetByStaff;

    /** What the account's owner reported (suspended, closed); {@code null}: nothing, the account is usable. */
    @Enumerated(EnumType.STRING)
    private RequesterAccountState requesterAccountState;

    /**
     * The staff member who suspended or terminated the requester's account (support v6). An appeal is never assigned
     * to them nor answered by them.
     */
    private UUID restrictedBy;

    /** The damage claim this internal case follows (claims v2); {@code null} for other cases. */
    private UUID claimId;

    private SupportCase(SupportCaseId id, Requester requester, CaseTopic topic, String subject, Optional<Trip> trip,
                        CaseOrigin origin, boolean internal, CasePriority priority, Instant now) {
        this.id = Guard.notNull(id, "id");
        this.requester = Guard.notNull(requester, "requester");
        this.topic = Guard.notNull(topic, "topic");
        if (!topic.isFor(requester.kind())) {
            throw new BusinessRuleViolationException("Pick a topic about renting");
        }
        this.subject = subjectOf(subject);
        trip.ifPresent(t -> {
            if (!t.involves(requester)) {
                throw new ForbiddenOperationException("This trip isn't yours");
            }
        });
        this.trip = trip.map(CaseTrip::of).orElse(null);
        this.origin = Guard.notNull(origin, "origin");
        this.internal = internal;
        this.priority = Guard.notNull(priority, "priority");
        this.status = CaseStatus.NEW;
        this.statusChangedAt = Guard.notNull(now, "now");
        this.openedAt = now;
        this.lastActivityAt = now;
    }

    /**
     * A renter or host asks for help: the case opens with their first message, its priority from the topic and the
     * trip, and support's first reply due by the SLA.
     *
     * @param activeCasesOfRequester the requester's cases not yet solved
     */
    public static CaseOpening openByRequester(SupportCaseId id, CaseEntryId entryId, Requester requester,
                                              CaseTopic topic, String subject, Optional<Trip> trip, String message,
                                              long activeCasesOfRequester, Optional<RequesterStanding> standing,
                                              SlaPolicy sla, Instant now, LocalDate today) {
        RequesterStanding.ensureMayOpen(standing, topic, now);
        if (activeCasesOfRequester >= MAX_ACTIVE_PER_REQUESTER) {
            throw new BusinessRuleViolationException(("You have %d open requests. Reply in one of them, or wait "
                    + "until one is solved.").formatted(activeCasesOfRequester));
        }
        Guard.notNull(trip, "trip");
        SupportCase opened = new SupportCase(id, requester, topic, subject, trip, CaseOrigin.REQUESTER, false,
                PriorityRules.of(topic, trip, today), now);
        opened.copyStanding(standing);
        CaseEntry first = opened.requesterWrites(entryId, message, sla, now);
        opened.recordOpened(now);
        return new CaseOpening(opened, first);
    }

    /**
     * An agent opens a case for a renter or host (after a phone call, for example) with a public message to them;
     * the case is the agent's and waits for the requester.
     */
    public static CaseOpening openByStaff(SupportCaseId id, CaseEntryId entryId, Requester requester,
                                          CaseTopic topic, String subject, Optional<Trip> trip, Assignee agent,
                                          String message, Optional<RequesterStanding> standing, Instant now,
                                          LocalDate today) {
        Guard.notNull(agent, "agent");
        Guard.notNull(trip, "trip");
        SupportCase opened = new SupportCase(id, requester, topic, subject, trip, CaseOrigin.STAFF, false,
                PriorityRules.of(topic, trip, today), now);
        opened.copyStanding(standing);
        opened.recordOpened(now);
        CaseEntry first = opened.agentReplies(entryId, agent, message, CaseStatus.PENDING, now);
        return new CaseOpening(opened, first);
    }

    /**
     * The system opens a staff-only case about an account when something another module reported needs a person
     * (a refund or payout that failed, a bank dispute). High priority; a note answers it.
     */
    public static CaseOpening openInternal(SupportCaseId id, CaseEntryId entryId, Requester requester,
                                           CaseTopic topic, String subject, Optional<Trip> trip, String description,
                                           UUID sourceEventId, SlaPolicy sla, Instant now) {
        Guard.notNull(trip, "trip");
        SupportCase opened = new SupportCase(id, requester, topic, subject, trip, CaseOrigin.SYSTEM, true,
                CasePriority.HIGH, now);
        opened.sourceEventId = Guard.notNull(sourceEventId, "sourceEventId");
        long sequence = opened.next(EntryVisibility.INTERNAL, EntryAuthor.SYSTEM, description, now);
        opened.startWaiting(sla, now);
        opened.recordOpened(now);
        return new CaseOpening(opened, CaseEntry.bySystem(entryId, id, sequence, EntryVisibility.INTERNAL,
                description, now));
    }

    /**
     * A host filed a damage claim (claims v2): the system opens a staff-only case about the host that follows the
     * claim from the start, so the claim is in the support queue and its history in one place. It waits on hold while
     * the renter may answer.
     */
    public static CaseOpening openForClaim(SupportCaseId id, CaseEntryId entryId, Requester host, UUID claimId,
                                           String subject, Optional<Trip> trip, String description,
                                           UUID sourceEventId, Instant now) {
        Guard.notNull(trip, "trip");
        SupportCase opened = new SupportCase(id, host, CaseTopic.DAMAGE, subject, trip, CaseOrigin.SYSTEM, true,
                CasePriority.NORMAL, now);
        opened.sourceEventId = Guard.notNull(sourceEventId, "sourceEventId");
        opened.claimId = Guard.notNull(claimId, "claimId");
        long sequence = opened.next(EntryVisibility.INTERNAL, EntryAuthor.SYSTEM, description, now);
        opened.changeStatus(CaseStatus.ON_HOLD, now);
        opened.recordOpened(now);
        return new CaseOpening(opened, CaseEntry.bySystemFor(sourceEventId, entryId, id, sequence, description, now));
    }

    /**
     * The claim this case follows moved on (claims v2): a system line for staff, and the case follows the claim:
     * on hold while nothing is to do, open with the reply clock running while staff must decide (a solved case opens
     * again), solved once the claim is settled (internal: no email). A closed case never changes.
     *
     * @return the system line, or empty when the case is closed
     */
    public Optional<CaseEntry> claimProgressed(UUID sourceEventId, CaseEntryId entryId, String line,
                                               ClaimCaseStage stage, SlaPolicy sla, Instant now) {
        Guard.notNull(stage, "stage");
        if (Objects.isNull(claimId)) {
            throw new BusinessRuleViolationException("This case doesn't follow a damage claim");
        }
        if (status == CaseStatus.CLOSED) {
            return Optional.empty();
        }
        switch (stage) {
            case WAITING -> {
                stopWaiting();
                this.solvedAt = null;
                changeStatus(CaseStatus.ON_HOLD, now);
            }
            case NEEDS_DECISION -> {
                this.solvedAt = null;
                changeStatus(CaseStatus.OPEN, now);
                if (Objects.isNull(awaitingReplySince)) {
                    startWaiting(sla, now);
                }
            }
            case SETTLED -> {
                stopWaiting();
                if (status != CaseStatus.SOLVED) {
                    solve(EntryAuthor.SYSTEM, now, false);
                }
            }
        }
        long sequence = next(EntryVisibility.INTERNAL, EntryAuthor.SYSTEM, line, now);
        return Optional.of(CaseEntry.bySystemFor(sourceEventId, entryId, id, sequence, line, now));
    }

    /**
     * The requester writes in the thread: a pending or solved case opens again and support's reply becomes due
     * (the clock keeps running when it already was).
     */
    public CaseEntry requesterWrites(CaseEntryId entryId, String text, SlaPolicy sla, Instant now) {
        ensureNotClosed("This request is closed. Open a new one and we'll pick it up from there.");
        ensurePublic();
        if (status == CaseStatus.PENDING || status == CaseStatus.SOLVED) {
            changeStatus(CaseStatus.OPEN, now);
            this.solvedAt = null;
        }
        long sequence = next(EntryVisibility.PUBLIC, EntryAuthor.REQUESTER, text, now);
        this.requesterLastReadSequence = sequence;
        if (Objects.isNull(awaitingReplySince)) {
            startWaiting(sla, now);
        }
        return CaseEntry.byRequester(entryId, id, sequence, requester, textOf(text), now);
    }

    /**
     * An agent answers the requester. The reply stops the SLA clock; the case is assigned to the agent when nobody
     * had it, and then waits for the requester ({@code then} = PENDING), stays open, goes on hold or is solved.
     */
    public CaseEntry agentReplies(CaseEntryId entryId, Assignee agent, String text, CaseStatus then, Instant now) {
        Guard.notNull(agent, "agent");
        ensureNotClosed("This case is closed");
        if (internal) {
            throw new BusinessRuleViolationException("An internal case has no requester to reply to: add a note");
        }
        if (requesterAccountState == RequesterAccountState.CLOSED) {
            throw new BusinessRuleViolationException("The account is closed and nobody would read a reply: add a note");
        }
        ensureNotTheDecider(agent);
        CaseStatus next = Objects.requireNonNullElse(then, CaseStatus.PENDING);
        ensureAgentMaySet(next);
        if (Objects.isNull(assignee)) {
            this.assignee = agent;
        }
        long sequence = next(EntryVisibility.PUBLIC, EntryAuthor.AGENT, text, now);
        this.lastAgentReplySequence = sequence;
        if (Objects.isNull(firstRepliedAt)) {
            this.firstRepliedAt = now;
        }
        stopWaiting();
        boolean solving = next == CaseStatus.SOLVED;
        registerEvent(SupportReplyPosted.of(id.value(), requester.kind().name(), requester.accountId(), subject,
                agent.firstName(), solving, now));
        if (solving) {
            solve(EntryAuthor.AGENT, now);
        } else {
            changeStatus(next, now);
        }
        return CaseEntry.byAgent(entryId, id, sequence, agent, EntryVisibility.PUBLIC, textOf(text), now);
    }

    /** An agent writes a note only staff see. On an internal case the note is the answer: it stops the clock. */
    public CaseEntry agentAddsNote(CaseEntryId entryId, Assignee agent, String text, Instant now) {
        Guard.notNull(agent, "agent");
        ensureNotClosed("This case is closed");
        long sequence = next(EntryVisibility.INTERNAL, EntryAuthor.AGENT, text, now);
        if (internal) {
            if (Objects.isNull(firstRepliedAt)) {
                this.firstRepliedAt = now;
            }
            stopWaiting();
            if (Objects.isNull(assignee)) {
                this.assignee = agent;
            }
            if (status == CaseStatus.NEW) {
                changeStatus(CaseStatus.OPEN, now);
            }
        }
        return CaseEntry.byAgent(entryId, id, sequence, agent, EntryVisibility.INTERNAL, textOf(text), now);
    }

    /** Gives the case to an agent ({@code null}: nobody). A new case taken by someone is open. */
    public void assign(Assignee agent, Instant now) {
        ensureNotClosed("This case is closed");
        if (Objects.nonNull(agent)) {
            ensureNotTheDecider(agent);
        }
        this.assignee = agent;
        if (Objects.nonNull(agent) && status == CaseStatus.NEW) {
            changeStatus(CaseStatus.OPEN, now);
        }
    }

    /**
     * Staff change the priority; a reply that is due is due by the new priority's target. From then on the trip-day
     * rule leaves the priority alone ({@link #raisePriorityForTrip}).
     */
    public void reprioritize(CasePriority newPriority, SlaPolicy sla) {
        ensureNotClosed("This case is closed");
        this.priority = Guard.notNull(newPriority, "priority");
        this.prioritySetByStaff = true;
        recomputeReplyDue(sla);
    }

    /**
     * The trip-day rule ({@link PriorityRules}) applied again to the trip as Booking reports it now: a case about a
     * trip that now runs or starts today or tomorrow becomes more urgent. Only upwards, only while the case is
     * handled, and never over a priority staff chose. Staff see why in a system line (returned).
     */
    public Optional<CaseEntry> raisePriorityForTrip(CaseEntryId entryId, Trip current, SlaPolicy sla,
                                                    LocalDate today, Instant now) {
        Guard.notNull(current, "trip");
        if (!status.isActive() || prioritySetByStaff || Objects.isNull(trip)
                || !trip.bookingId().equals(current.bookingId())) {
            return Optional.empty();
        }
        CasePriority byRule = PriorityRules.of(topic, Optional.of(current), today);
        if (!byRule.isMoreUrgentThan(priority)) {
            return Optional.empty();
        }
        CasePriority before = priority;
        this.priority = byRule;
        recomputeReplyDue(sla);
        String when = "IN_PROGRESS".equals(current.status()) ? "is under way"
                : current.startDate().isAfter(today) ? "starts tomorrow" : "starts today";
        String line = "Priority raised from %s to %s: the trip %s.".formatted(label(before), label(byRule), when);
        long sequence = next(EntryVisibility.INTERNAL, EntryAuthor.SYSTEM, line, now);
        return Optional.of(CaseEntry.bySystem(entryId, id, sequence, EntryVisibility.INTERNAL, line, now));
    }

    /**
     * Support's reply is late: reported once per due time ({@link SupportReplyOverdue}), and only for urgent and high
     * cases, so the assignee (or the team) hears of it. Returns whether it was reported now.
     */
    public boolean reportOverdue(Instant now) {
        if (!status.isActive() || Objects.isNull(replyDueAt) || !replyDueAt.isBefore(now)
                || !OVERDUE_REPORTED.contains(priority) || replyDueAt.equals(overdueReportedFor)) {
            return false;
        }
        this.overdueReportedFor = replyDueAt;
        registerEvent(SupportReplyOverdue.of(id.value(), subject, priority.name(), internal,
                Objects.isNull(assignee) ? null : assignee.agentId(), replyDueAt, now));
        return true;
    }

    /**
     * The requester's account was suspended or closed by its owner. Staff see a system line on the case; when it is
     * closed, a case waiting for the requester is solved, without an email, because nobody can answer any more.
     * Idempotent: the same state again changes nothing. Returns the system line.
     */
    public Optional<CaseEntry> requesterAccountChanged(CaseEntryId entryId, RequesterAccountState state,
                                                       UUID decidedBy, Instant now) {
        Guard.notNull(state, "state");
        if (!status.isActive() || state == requesterAccountState) {
            return Optional.empty();
        }
        this.requesterAccountState = state;
        if (state != RequesterAccountState.CLOSED) {
            this.restrictedBy = decidedBy;
        }
        String whose = requester.kind() == RequesterKind.RENTER ? "renter" : "host";
        String line = switch (state) {
            case CLOSED -> "The %s's account was closed.".formatted(whose);
            case TERMINATED -> "The %s's account was terminated by staff.".formatted(whose);
            case SUSPENDED -> "The %s's account was suspended.".formatted(whose);
        };
        if (state == RequesterAccountState.CLOSED && status == CaseStatus.PENDING) {
            stopWaiting();
            solve(EntryAuthor.SYSTEM, now, false);
            line += " Solved, as nobody can answer any more.";
        }
        long sequence = next(EntryVisibility.INTERNAL, EntryAuthor.SYSTEM, line, now);
        return Optional.of(CaseEntry.bySystem(entryId, id, sequence, EntryVisibility.INTERNAL, line, now));
    }

    /**
     * Staff lifted the suspension or termination (support v6): the account is usable again. A system line tells staff;
     * idempotent.
     */
    public Optional<CaseEntry> requesterReinstated(CaseEntryId entryId, Instant now) {
        if (!status.isActive() || Objects.isNull(requesterAccountState)
                || requesterAccountState == RequesterAccountState.CLOSED) {
            return Optional.empty();
        }
        this.requesterAccountState = null;
        String whose = requester.kind() == RequesterKind.RENTER ? "renter" : "host";
        String line = "The %s's account was reinstated.".formatted(whose);
        long sequence = next(EntryVisibility.INTERNAL, EntryAuthor.SYSTEM, line, now);
        return Optional.of(CaseEntry.bySystem(entryId, id, sequence, EntryVisibility.INTERNAL, line, now));
    }

    public boolean isAppeal() {
        return topic == CaseTopic.APPEAL;
    }

    /**
     * An agent sets the status without writing: open (working on it, a solved case is reopened), pending (waiting
     * for the requester), on hold (waiting for someone else) or solved. Pending, on hold and solved stop the clock.
     */
    public void setStatusByAgent(CaseStatus target, Assignee agent, Instant now) {
        Guard.notNull(target, "status");
        Guard.notNull(agent, "agent");
        ensureNotClosed("This case is closed");
        ensureAgentMaySet(target);
        if ((internal || requesterAccountState == RequesterAccountState.CLOSED) && target == CaseStatus.PENDING) {
            throw new BusinessRuleViolationException("Nobody can answer this case, so it can't wait for the requester");
        }
        if (target == status) {
            return;
        }
        if (Objects.isNull(assignee)) {
            this.assignee = agent;
        }
        if (target == CaseStatus.SOLVED) {
            stopWaiting();
            solve(EntryAuthor.AGENT, now);
            return;
        }
        if (target != CaseStatus.OPEN) {
            stopWaiting();
        }
        this.solvedAt = null;
        changeStatus(target, now);
    }

    /** The requester says the matter is settled. */
    public void solveByRequester(Instant now) {
        ensureNotClosed("This request is already closed");
        ensurePublic();
        if (status == CaseStatus.SOLVED) {
            return;
        }
        stopWaiting();
        solve(EntryAuthor.REQUESTER, now);
    }

    /** Support has waited this long for the requester (pending since {@code pendingBefore} or earlier): solved. */
    public boolean autoSolveIfWaitingSince(Instant pendingBefore, Instant now) {
        if (status != CaseStatus.PENDING || statusChangedAt.isAfter(pendingBefore)) {
            return false;
        }
        solve(EntryAuthor.SYSTEM, now);
        return true;
    }

    /** Solved long enough ({@code solvedBefore} or earlier): closed for good. */
    public boolean closeIfSolvedSince(Instant solvedBefore, Instant now) {
        if (status != CaseStatus.SOLVED || solvedAt.isAfter(solvedBefore)) {
            return false;
        }
        changeStatus(CaseStatus.CLOSED, now);
        this.closedAt = now;
        return true;
    }

    /** The requester rates the help, once the case is solved; a new rating replaces theirs until it is closed. */
    public void rate(int rating, String comment, Instant now) {
        ensurePublic();
        if (status != CaseStatus.SOLVED) {
            throw new BusinessRuleViolationException(status == CaseStatus.CLOSED
                    ? "This request is closed" : "You can rate the help once your request is solved");
        }
        this.satisfaction = new Satisfaction(rating, comment, now);
    }

    /** The requester has seen the thread up to {@code upToSequence}; never backwards, never past the newest entry. */
    public boolean markReadByRequester(long upToSequence) {
        ensurePublic();
        Guard.isTrue(upToSequence >= 0, "The read marker cannot be negative");
        long target = Math.min(upToSequence, lastSequence);
        if (target <= requesterLastReadSequence) {
            return false;
        }
        this.requesterLastReadSequence = target;
        return true;
    }

    /** Throws (as "not found", so other people's cases stay invisible) unless this is the requester's own case. */
    public void ensureVisibleTo(RequesterKind kind, UUID accountId) {
        if (internal || !requester.is(kind, accountId)) {
            throw new SupportCaseNotFoundException(id);
        }
    }

    /** Support's reply is late. */
    public boolean isBreached(Instant now) {
        return Objects.nonNull(replyDueAt) && replyDueAt.isBefore(now);
    }

    /** There is an agent's reply the requester has not read. */
    public boolean hasUnreadReply() {
        return lastAgentReplySequence > requesterLastReadSequence;
    }

    public boolean isClosed() {
        return status == CaseStatus.CLOSED;
    }

    public Optional<CaseTrip> trip() {
        return Optional.ofNullable(trip);
    }

    public Optional<CaseListing> listing() {
        return Optional.ofNullable(listing);
    }

    /**
     * The case is about this car (support v6), set once right after the case opened. A renter or host asking for help
     * may only name a car they list; staff may name any car.
     */
    public void aboutCar(ListedCar car) {
        Guard.notNull(car, "car");
        if (Objects.nonNull(listing)) {
            throw new BusinessRuleViolationException("The case is already about a car");
        }
        if (origin == CaseOrigin.REQUESTER && !car.isListedBy(requester)) {
            throw new ForbiddenOperationException("This car isn't yours");
        }
        this.listing = CaseListing.of(car);
    }

    private void recordOpened(Instant now) {
        registerEvent(SupportCaseOpened.of(id.value(), requester.kind().name(), requester.accountId(), topic.name(),
                subject, priority.name(), origin.name(), internal, now));
    }

    private void solve(EntryAuthor by, Instant now) {
        solve(by, now, true);
    }

    /** {@code tellRequester} false: no {@link SupportCaseSolved}, so no email (the account is gone). */
    private void solve(EntryAuthor by, Instant now, boolean tellRequester) {
        changeStatus(CaseStatus.SOLVED, now);
        this.solvedAt = now;
        if (!internal && tellRequester) {
            registerEvent(SupportCaseSolved.of(id.value(), requester.kind().name(), requester.accountId(), subject,
                    by.name(), now));
        }
    }

    private void startWaiting(SlaPolicy sla, Instant now) {
        this.awaitingReplySince = now;
        this.replyDueAt = Guard.notNull(sla, "sla").replyDue(priority, now, Objects.nonNull(firstRepliedAt));
    }

    private void stopWaiting() {
        this.awaitingReplySince = null;
        this.replyDueAt = null;
    }

    private void recomputeReplyDue(SlaPolicy sla) {
        if (Objects.nonNull(awaitingReplySince)) {
            this.replyDueAt = Guard.notNull(sla, "sla").replyDue(priority, awaitingReplySince,
                    Objects.nonNull(firstRepliedAt));
        }
    }

    private static String label(CasePriority value) {
        return value.name().toLowerCase(Locale.ROOT);
    }

    private void changeStatus(CaseStatus next, Instant now) {
        if (next != status) {
            this.status = next;
            this.statusChangedAt = now;
        }
    }

    private long next(EntryVisibility visibility, EntryAuthor author, String text, Instant now) {
        String body = textOf(text);
        this.lastSequence = lastSequence + 1;
        if (visibility == EntryVisibility.PUBLIC) {
            this.lastPublicSequence = lastSequence;
            this.lastPreview = preview(body);
            this.lastAuthor = author;
        }
        this.lastActivityAt = now;
        return lastSequence;
    }

    private void ensureNotClosed(String message) {
        if (status == CaseStatus.CLOSED) {
            throw new BusinessRuleViolationException(message);
        }
    }

    private void ensurePublic() {
        if (internal) {
            throw new SupportCaseNotFoundException(id);
        }
    }

    private static void ensureAgentMaySet(CaseStatus target) {
        if (!AGENT_SETS.contains(target)) {
            throw new BusinessRuleViolationException("Set the case to open, pending, on hold or solved");
        }
    }

    private static String subjectOf(String subject) {
        String value = Guard.notBlank(subject, "subject").replaceAll("\\s+", " ");
        if (value.length() < MIN_SUBJECT || value.length() > MAX_SUBJECT) {
            throw new BusinessRuleViolationException("A subject is %d to %d characters".formatted(MIN_SUBJECT,
                    MAX_SUBJECT));
        }
        return value;
    }

    private static String textOf(String text) {
        if (Objects.isNull(text) || text.isBlank()) {
            throw new BusinessRuleViolationException("Write a message");
        }
        String body = text.strip();
        if (body.length() > CaseEntry.MAX_TEXT) {
            throw new BusinessRuleViolationException("A message is at most %d characters".formatted(CaseEntry.MAX_TEXT));
        }
        return body;
    }

    private static String preview(String text) {
        String line = text.replaceAll("\\s+", " ").strip();
        return line.length() <= MAX_PREVIEW ? line : line.substring(0, MAX_PREVIEW - 1) + "…";
    }

    /** A new case of an account staff restricted carries its state, and who decided for an appeal. */
    private void copyStanding(Optional<RequesterStanding> standing) {
        Guard.notNull(standing, "standing");
        standing.filter(RequesterStanding::isRestricted).ifPresent(known -> {
            this.requesterAccountState = known.getState();
            this.restrictedBy = known.getRestrictedBy();
        });
    }

    /** An appeal goes to someone who didn't take the decision (EU DSA Article 20). */
    private void ensureNotTheDecider(Assignee agent) {
        if (isAppeal() && Objects.nonNull(restrictedBy) && restrictedBy.equals(agent.agentId())) {
            throw new BusinessRuleViolationException("You took this decision: someone else must handle the appeal");
        }
    }
}
