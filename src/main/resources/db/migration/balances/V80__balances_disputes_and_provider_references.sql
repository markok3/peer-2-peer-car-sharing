-- Balances, payments plan v3, slice 6: disputes held against the host, the payment provider's fees, and the provider
-- object each ledger fact is about (so reconciliation can match the provider's records). Entries booked before keep
-- provider_ref NULL: the ledger is append-only, nothing is back-filled.
ALTER TABLE balances.journal_entries
    DROP CONSTRAINT journal_entries_type_check,
    ADD CONSTRAINT journal_entries_type_check CHECK (type IN ('TRIP_CHARGED', 'EARNING_RELEASED', 'TRIP_REFUNDED',
        'PAYOUT_SENT', 'DISPUTE_OPENED', 'DISPUTE_WON', 'DISPUTE_LOST', 'PROVIDER_FEE', 'ADJUSTMENT')),
    ADD COLUMN provider_ref VARCHAR(255);
CREATE INDEX journal_entries_provider_ref_idx ON balances.journal_entries (provider_ref) WHERE provider_ref IS NOT NULL;

-- Money renters' banks hold back from the host's disputed trips; payouts stop while it is not zero.
ALTER TABLE balances.host_balances
    ADD COLUMN disputed_minor BIGINT NOT NULL DEFAULT 0 CHECK (disputed_minor >= 0);
ALTER TABLE balances.host_balances_aud
    ADD COLUMN disputed_minor BIGINT;

ALTER TABLE balances.host_earnings
    ADD COLUMN open_disputes INTEGER NOT NULL DEFAULT 0 CHECK (open_disputes >= 0);
ALTER TABLE balances.host_earnings_aud
    ADD COLUMN open_disputes INTEGER;
