-- Damage claims v2 (docs/claims/damage-claims-v2-resolution-centre-and-payment.md, section 5): what a renter paid
-- for a damage claim is the host's, with no platform fee. It is an earning of kind CLAIM (one per claim, released and
-- paid out like a trip's) and the ledger books it as CLAIM_PAID (PROVIDER_CLEARING debit, HOST_PENDING credit).

ALTER TABLE balances.host_earnings
    ADD COLUMN kind     VARCHAR(10) NOT NULL DEFAULT 'TRIP' CHECK (kind IN ('TRIP', 'CLAIM')),
    ADD COLUMN claim_id UUID;

ALTER TABLE balances.host_earnings_aud
    ADD COLUMN kind     VARCHAR(10),
    ADD COLUMN claim_id UUID;

-- One earning per trip and one per claim; a claim's earning has the trip's booking but no trip payment.
ALTER TABLE balances.host_earnings
    DROP CONSTRAINT host_earnings_booking_id_key,
    DROP CONSTRAINT host_earnings_trip_payment_id_key,
    ALTER COLUMN trip_payment_id DROP NOT NULL,
    ADD CONSTRAINT host_earnings_kind_source_check CHECK (
        (kind = 'TRIP' AND trip_payment_id IS NOT NULL AND claim_id IS NULL)
            OR (kind = 'CLAIM' AND claim_id IS NOT NULL AND trip_payment_id IS NULL));

CREATE UNIQUE INDEX host_earnings_trip_booking_uq ON balances.host_earnings (booking_id) WHERE kind = 'TRIP';
CREATE UNIQUE INDEX host_earnings_trip_payment_uq ON balances.host_earnings (trip_payment_id)
    WHERE trip_payment_id IS NOT NULL;
CREATE UNIQUE INDEX host_earnings_claim_uq ON balances.host_earnings (claim_id) WHERE claim_id IS NOT NULL;

ALTER TABLE balances.journal_entries
    DROP CONSTRAINT journal_entries_type_check,
    ADD CONSTRAINT journal_entries_type_check CHECK (type IN ('TRIP_CHARGED', 'EARNING_RELEASED', 'TRIP_REFUNDED',
        'PAYOUT_SENT', 'DISPUTE_OPENED', 'DISPUTE_WON', 'DISPUTE_LOST', 'PROVIDER_FEE', 'GOODWILL_REFUNDED',
        'CLAIM_PAID', 'ADJUSTMENT'));
