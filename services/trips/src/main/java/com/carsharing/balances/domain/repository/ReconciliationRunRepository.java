package com.carsharing.balances.domain.repository;

import com.carsharing.balances.domain.model.ReconciliationRun;
import com.carsharing.balances.domain.model.ReconciliationRunId;
import java.util.Optional;
import org.springframework.data.repository.Repository;

/** Reconciliation runs are never deleted. */
public interface ReconciliationRunRepository extends Repository<ReconciliationRun, ReconciliationRunId> {

    ReconciliationRun save(ReconciliationRun run);

    /** The finished run whose window ends last: the next run starts where it ended. */
    Optional<ReconciliationRun> findTopByFinishedAtIsNotNullOrderByWindowToDesc();
}
