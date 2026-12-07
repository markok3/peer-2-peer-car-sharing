package com.carsharing.balances.domain.repository;

import com.carsharing.balances.domain.model.ProcessedPayoutEvent;
import org.springframework.data.repository.Repository;

/** Payout provider events already handled (never deleted). */
public interface ProcessedPayoutEventRepository extends Repository<ProcessedPayoutEvent, String> {

    ProcessedPayoutEvent save(ProcessedPayoutEvent event);

    boolean existsById(String id);
}
