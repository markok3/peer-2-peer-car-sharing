package com.carsharing.support.domain.repository;

import com.carsharing.support.domain.enums.EntryVisibility;
import com.carsharing.support.domain.model.CaseEntry;
import com.carsharing.support.domain.model.CaseEntryId;
import com.carsharing.support.domain.model.SupportCaseId;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Limit;
import org.springframework.data.repository.Repository;

/**
 * Entries are never deleted. Spring Data repository of the {@link CaseEntry} aggregate. A thread is read newest
 * first by sequence (the cursor), backed by the unique index {@code (case_id, sequence)}.
 */
public interface CaseEntryRepository extends Repository<CaseEntry, CaseEntryId> {

    CaseEntry save(CaseEntry entry);

    /** Whether a system line from this event was already added (claims v2). */
    boolean existsBySourceEventId(UUID sourceEventId);

    /** The newest entries of a case, newest first (staff: notes included). */
    List<CaseEntry> findByCaseIdOrderBySequenceDesc(SupportCaseId caseId, Limit limit);

    List<CaseEntry> findByCaseIdAndSequenceLessThanOrderBySequenceDesc(SupportCaseId caseId, long sequence,
                                                                       Limit limit);

    /** The requester's view: public entries only. */
    List<CaseEntry> findByCaseIdAndVisibilityOrderBySequenceDesc(SupportCaseId caseId, EntryVisibility visibility,
                                                                Limit limit);

    List<CaseEntry> findByCaseIdAndVisibilityAndSequenceLessThanOrderBySequenceDesc(SupportCaseId caseId,
                                                                                   EntryVisibility visibility,
                                                                                   long sequence, Limit limit);
}
