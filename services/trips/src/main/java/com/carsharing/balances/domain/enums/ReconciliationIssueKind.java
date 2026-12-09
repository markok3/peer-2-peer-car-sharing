package com.carsharing.balances.domain.enums;

/** Something the daily reconciliation found that staff must look at. */
public enum ReconciliationIssueKind {
    /** A host's running balance disagreed with the ledger; it was rebuilt from the postings. */
    BALANCE_REBUILT,
    /** The provider moved money for an object no ledger fact is about. */
    NOT_IN_LEDGER,
    /** The provider and the ledger moved different amounts for the same object. */
    AMOUNT_MISMATCH,
    /** The ledger booked money for a provider object the provider has no record of. */
    NOT_AT_PROVIDER
}
