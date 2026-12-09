package com.carsharing.support.domain.repository;

import com.carsharing.support.domain.enums.CaseStatus;
import com.carsharing.support.domain.enums.RequesterKind;
import com.carsharing.support.domain.model.SupportCase;
import com.carsharing.support.domain.model.SupportCaseId;
import jakarta.persistence.LockModeType;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.repository.Repository;

/**
 * Cases are never deleted; they are closed. Spring Data repository of the {@link SupportCase} aggregate; saving
 * publishes its domain events. Queues are {@link SupportCaseSpecifications}.
 */
public interface SupportCaseRepository extends Repository<SupportCase, SupportCaseId>,
        JpaSpecificationExecutor<SupportCase> {

    SupportCase save(SupportCase supportCase);

    Optional<SupportCase> findById(SupportCaseId id);

    /**
     * Loads the case and locks its row until the transaction ends ({@code SELECT ... FOR UPDATE}), so two entries
     * written at the same time get consecutive sequences instead of a version conflict.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<SupportCase> findForPostingById(SupportCaseId id);

    /** The case that follows a damage claim (claims v2), its row locked like {@link #findForPostingById}. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<SupportCase> findForPostingByClaimId(UUID claimId);

    /** A requester's own cases (internal ones excluded), latest activity first. */
    List<SupportCase> findByRequester_KindAndRequester_AccountIdAndInternalFalseOrderByLastActivityAtDesc(
            RequesterKind kind, UUID accountId);

    long countByRequester_KindAndRequester_AccountIdAndInternalFalseAndStatusIn(RequesterKind kind, UUID accountId,
                                                                               Collection<CaseStatus> statuses);

    /** Whether the system already opened a case for this event. */
    boolean existsBySourceEventId(UUID sourceEventId);

    List<SupportCase> findByStatusAndStatusChangedAtBefore(CaseStatus status, Instant before);

    List<SupportCase> findByStatusAndSolvedAtBefore(CaseStatus status, Instant before);

    /** An account's cases in these statuses (internal ones included). */
    List<SupportCase> findByRequester_KindAndRequester_AccountIdAndStatusIn(RequesterKind kind, UUID accountId,
                                                                           Collection<CaseStatus> statuses);

    long countBySatisfaction_RatingAndSatisfaction_RatedAtAfter(Integer rating, Instant after);

    /** At most {@code limit} cases matching the specification, in the given order. */
    default List<SupportCase> findMatching(Specification<SupportCase> specification, Sort sort, int limit) {
        return findBy(specification, query -> query.sortBy(sort).limit(limit).all());
    }
}
