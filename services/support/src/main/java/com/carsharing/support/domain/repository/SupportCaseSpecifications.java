package com.carsharing.support.domain.repository;

import com.carsharing.support.domain.enums.CasePriority;
import com.carsharing.support.domain.enums.CaseStatus;
import com.carsharing.support.domain.enums.RequesterKind;
import com.carsharing.support.domain.model.SupportCase;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Objects;
import java.util.UUID;
import org.springframework.data.jpa.domain.Specification;

/**
 * The filters staff queues and numbers are built from. Paths follow the aggregate's embedded value objects
 * ({@code assignee.agentId}, {@code requester.accountId}).
 */
public final class SupportCaseSpecifications {

    private SupportCaseSpecifications() {
    }

    public static Specification<SupportCase> statusIn(Collection<CaseStatus> statuses) {
        return (root, query, cb) -> root.get("status").in(statuses);
    }

    public static Specification<SupportCase> assignedTo(UUID agentId) {
        return (root, query, cb) -> cb.equal(root.get("assignee").get("agentId"), agentId);
    }

    public static Specification<SupportCase> unassigned() {
        return (root, query, cb) -> cb.isNull(root.get("assignee").get("agentId"));
    }

    public static Specification<SupportCase> internal(boolean internal) {
        return (root, query, cb) -> cb.equal(root.get("internal"), internal);
    }

    public static Specification<SupportCase> priority(CasePriority priority) {
        return (root, query, cb) -> cb.equal(root.get("priority"), priority);
    }

    /** Cases about a car (support v6); every case when {@code listingId} is empty. */
    public static Specification<SupportCase> aboutCar(UUID listingId) {
        return (root, query, cb) -> Objects.isNull(listingId) ? null
                : cb.equal(root.get("listing").get("listingId"), listingId);
    }

    /** The case that follows a damage claim (claims v2); every case when {@code claimId} is empty. */
    public static Specification<SupportCase> followingClaim(UUID claimId) {
        return (root, query, cb) -> Objects.isNull(claimId) ? null : cb.equal(root.get("claimId"), claimId);
    }

    /** Cases about a trip (support v6); every case when {@code bookingId} is empty. */
    public static Specification<SupportCase> aboutTrip(UUID bookingId) {
        return (root, query, cb) -> Objects.isNull(bookingId) ? null
                : cb.equal(root.get("trip").get("bookingId"), bookingId);
    }

    public static Specification<SupportCase> requester(RequesterKind kind, UUID accountId) {
        return (root, query, cb) -> cb.and(cb.equal(root.get("requester").get("kind"), kind),
                cb.equal(root.get("requester").get("accountId"), accountId));
    }

    /** Support's reply is late. */
    public static Specification<SupportCase> replyDueBefore(Instant moment) {
        return (root, query, cb) -> cb.lessThan(root.get("replyDueAt"), moment);
    }

    /** Priority is one of these. */
    public static Specification<SupportCase> priorityIn(Collection<CasePriority> priorities) {
        return (root, query, cb) -> root.get("priority").in(priorities);
    }

    /** The current reply due time has not been reported as overdue yet. */
    public static Specification<SupportCase> overdueNotYetReported() {
        return (root, query, cb) -> cb.or(cb.isNull(root.get("overdueReportedFor")),
                cb.notEqual(root.get("overdueReportedFor"), root.get("replyDueAt")));
    }

    /**
     * Cases whose trip-day priority may have to go up: about a trip (as copied when opened) that starts by
     * {@code latestStart} and has not ended before {@code today}, priority not urgent and not chosen by staff.
     */
    public static Specification<SupportCase> tripPriorityMayRise(LocalDate today, LocalDate latestStart) {
        return (root, query, cb) -> cb.and(
                cb.isNotNull(root.get("trip").get("bookingId")),
                cb.lessThanOrEqualTo(root.get("trip").get("startDate"), latestStart),
                cb.greaterThanOrEqualTo(root.get("trip").get("endDate"), today),
                cb.notEqual(root.get("priority"), CasePriority.URGENT),
                cb.isFalse(root.get("prioritySetByStaff")));
    }

    /** The requester has an agent's reply they have not read. */
    public static Specification<SupportCase> unreadByRequester() {
        return (root, query, cb) -> cb.greaterThan(root.<Long>get("lastAgentReplySequence"),
                root.<Long>get("requesterLastReadSequence"));
    }
}
