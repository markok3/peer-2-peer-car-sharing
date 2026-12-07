package com.carsharing.support.domain.repository;

import com.carsharing.support.domain.enums.CasePriority;
import com.carsharing.support.domain.enums.CaseStatus;
import com.carsharing.support.domain.enums.RequesterKind;
import com.carsharing.support.domain.model.SupportCase;
import java.time.Instant;
import java.util.Collection;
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

    public static Specification<SupportCase> requester(RequesterKind kind, UUID accountId) {
        return (root, query, cb) -> cb.and(cb.equal(root.get("requester").get("kind"), kind),
                cb.equal(root.get("requester").get("accountId"), accountId));
    }

    /** Support's reply is late. */
    public static Specification<SupportCase> replyDueBefore(Instant moment) {
        return (root, query, cb) -> cb.lessThan(root.get("replyDueAt"), moment);
    }

    /** The requester has an agent's reply they have not read. */
    public static Specification<SupportCase> unreadByRequester() {
        return (root, query, cb) -> cb.greaterThan(root.<Long>get("lastAgentReplySequence"),
                root.<Long>get("requesterLastReadSequence"));
    }
}
