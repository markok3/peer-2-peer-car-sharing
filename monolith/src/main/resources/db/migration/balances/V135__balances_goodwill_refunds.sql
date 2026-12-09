-- Support v6, slice 2: goodwill refunds from our support team are the platform's loss (GOODWILL_REFUNDED:
-- PLATFORM_LOSSES debit, PROVIDER_CLEARING credit); the host's earning doesn't change.
ALTER TABLE balances.journal_entries
    DROP CONSTRAINT journal_entries_type_check,
    ADD CONSTRAINT journal_entries_type_check CHECK (type IN ('TRIP_CHARGED', 'EARNING_RELEASED', 'TRIP_REFUNDED',
        'PAYOUT_SENT', 'DISPUTE_OPENED', 'DISPUTE_WON', 'DISPUTE_LOST', 'PROVIDER_FEE', 'GOODWILL_REFUNDED',
        'ADJUSTMENT'));
