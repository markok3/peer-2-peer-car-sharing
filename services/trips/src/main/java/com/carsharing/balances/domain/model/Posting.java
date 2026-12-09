package com.carsharing.balances.domain.model;

import com.carsharing.shared.domain.Guard;
import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;

/**
 * One line of a ledger entry: an amount (debit +, credit −, never zero) on an account, in the entry's currency.
 *
 * @param account     a {@link LedgerAccount} code
 * @param amountMinor signed, in the currency's smallest unit
 */
@Embeddable
public record Posting(@Column(name = "account") String account, @Column(name = "amount_minor") long amountMinor) {

    public Posting {
        account = new LedgerAccount(account).code();
        Guard.isTrue(amountMinor != 0, "a posting must move money");
    }

    public static Posting of(LedgerAccount account, long amountMinor) {
        return new Posting(account.code(), amountMinor);
    }

    public LedgerAccount ledgerAccount() {
        return new LedgerAccount(account);
    }
}
