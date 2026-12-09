-- Damage claims v3 (docs/claims/damage-claims-v3-unpaid-claims-collection.md): when a renter leaves a claim unpaid
-- for 30 days the platform's protection fund pays the host (CLAIM_COVERED); if the renter pays later the fund gets
-- it back (CLAIM_RECOVERED).

ALTER TABLE balances.journal_entries
    DROP CONSTRAINT journal_entries_type_check,
    ADD CONSTRAINT journal_entries_type_check CHECK (type IN ('TRIP_CHARGED', 'EARNING_RELEASED', 'TRIP_REFUNDED',
        'PAYOUT_SENT', 'DISPUTE_OPENED', 'DISPUTE_WON', 'DISPUTE_LOST', 'PROVIDER_FEE', 'GOODWILL_REFUNDED',
        'CLAIM_PAID', 'CLAIM_COVERED', 'CLAIM_RECOVERED', 'ADJUSTMENT'));
