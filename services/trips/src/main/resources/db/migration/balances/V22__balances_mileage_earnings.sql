-- Extra mileage v1 (docs/payments/extra-mileage-v1-charge-and-dispute.md): what a renter paid for a trip's extra
-- kilometres is the host's like the trip's price (kind MILEAGE, the same platform fee), one per booking, held while
-- the renter disputes it; the ledger books it (MILEAGE_CHARGED) and a refund our team decided (MILEAGE_REFUNDED).
ALTER TABLE balances.host_earnings
    DROP CONSTRAINT host_earnings_kind_check,
    DROP CONSTRAINT host_earnings_kind_source_check,
    ADD COLUMN held_for_review boolean DEFAULT false NOT NULL;

ALTER TABLE balances.host_earnings
    ADD CONSTRAINT host_earnings_kind_check CHECK (kind IN ('TRIP', 'CLAIM', 'DEPOSIT', 'MILEAGE')),
    ADD CONSTRAINT host_earnings_kind_source_check CHECK (
        (kind = 'TRIP' AND trip_payment_id IS NOT NULL AND claim_id IS NULL)
        OR (kind IN ('CLAIM', 'DEPOSIT') AND claim_id IS NOT NULL AND trip_payment_id IS NULL)
        OR (kind = 'MILEAGE' AND claim_id IS NULL AND trip_payment_id IS NULL));

ALTER TABLE balances.host_earnings_aud
    ADD COLUMN held_for_review boolean;

CREATE UNIQUE INDEX host_earnings_mileage_booking_uq ON balances.host_earnings (booking_id) WHERE kind = 'MILEAGE';

ALTER TABLE balances.journal_entries
    DROP CONSTRAINT journal_entries_type_check;

ALTER TABLE balances.journal_entries
    ADD CONSTRAINT journal_entries_type_check CHECK (type IN ('TRIP_CHARGED', 'EARNING_RELEASED', 'TRIP_REFUNDED',
        'PAYOUT_SENT', 'DISPUTE_OPENED', 'DISPUTE_WON', 'DISPUTE_LOST', 'PROVIDER_FEE', 'GOODWILL_REFUNDED',
        'CLAIM_PAID', 'CLAIM_COVERED', 'CLAIM_RECOVERED', 'DEPOSIT_CAPTURED', 'DEPOSIT_APPLIED', 'DEPOSIT_REFUNDED',
        'MILEAGE_CHARGED', 'MILEAGE_REFUNDED', 'ADJUSTMENT'));
