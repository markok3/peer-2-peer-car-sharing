package com.carsharing.balances.domain.repository;

import com.carsharing.balances.domain.model.ProviderTransaction;
import java.util.Collection;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;

/** Our copy of the payment provider's records; only ever added. */
public interface ProviderTransactionRepository extends Repository<ProviderTransaction, String> {

    ProviderTransaction save(ProviderTransaction transaction);

    boolean existsById(String id);

    /** The provider has a record about this object. */
    boolean existsBySource(String source);

    /** Everything the provider moved for this object, over all its records that must match the ledger. */
    @Query("select coalesce(sum(t.amountMinor), 0) from ProviderTransaction t where t.source = :source"
            + " and t.category in :categories")
    long sumBySource(String source, Collection<String> categories);
}
