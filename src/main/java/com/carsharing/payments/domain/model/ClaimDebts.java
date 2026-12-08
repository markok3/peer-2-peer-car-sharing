package com.carsharing.payments.domain.model;

import com.carsharing.payments.domain.exception.UnpaidClaimException;
import com.carsharing.shared.domain.Guard;
import java.time.Instant;
import java.util.List;

/**
 * What a renter still owes for damage claims (claims v3). A renter with an overdue claim can't pay for a new trip,
 * and so can't book, until they pay it, like Turo's unpaid invoices.
 */
public record ClaimDebts(List<ClaimCharge> unpaid) {

    public ClaimDebts {
        unpaid = List.copyOf(Guard.notNull(unpaid, "unpaid"));
    }

    public void ensureNoneOverdue(Instant now, ClaimCollectionPolicy policy) {
        List<ClaimCharge> overdue = unpaid.stream().filter(charge -> charge.isOverdue(now, policy)).toList();
        if (overdue.isEmpty()) {
            return;
        }
        Amount first = overdue.getFirst().getAmount();
        long owed = overdue.stream().map(ClaimCharge::getAmount).filter(first::sameCurrencyAs)
                .mapToLong(Amount::minor).sum();
        throw new UnpaidClaimException(new Amount(owed, first.currency()), overdue.size());
    }
}
