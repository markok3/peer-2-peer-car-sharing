-- Security deposit v1 (docs/payments/security-deposit-v1-plan.md, section 3): a renter's deposit taken for a damage
-- claim is held for the renter (RENTER_DEPOSITS) until it pays the claim (DEPOSIT_APPLIED: an earning of kind DEPOSIT,
-- the host's with no fee) and what is left goes back to the renter's card (DEPOSIT_REFUNDED).

ALTER TABLE balances.journal_entries
    DROP CONSTRAINT journal_entries_type_check,
    ADD CONSTRAINT journal_entries_type_check CHECK (type IN ('TRIP_CHARGED', 'EARNING_RELEASED', 'TRIP_REFUNDED',
        'PAYOUT_SENT', 'DISPUTE_OPENED', 'DISPUTE_WON', 'DISPUTE_LOST', 'PROVIDER_FEE', 'GOODWILL_REFUNDED',
        'CLAIM_PAID', 'CLAIM_COVERED', 'CLAIM_RECOVERED', 'DEPOSIT_CAPTURED', 'DEPOSIT_APPLIED', 'DEPOSIT_REFUNDED',
        'ADJUSTMENT'));

-- A claim can now have two earnings: what the deposit paid (DEPOSIT) and what the renter paid on top (CLAIM).
ALTER TABLE balances.host_earnings
    DROP CONSTRAINT host_earnings_kind_check,
    ADD CONSTRAINT host_earnings_kind_check CHECK (kind IN ('TRIP', 'CLAIM', 'DEPOSIT')),
    DROP CONSTRAINT host_earnings_kind_source_check,
    ADD CONSTRAINT host_earnings_kind_source_check CHECK (
        (kind = 'TRIP' AND trip_payment_id IS NOT NULL AND claim_id IS NULL)
            OR (kind IN ('CLAIM', 'DEPOSIT') AND claim_id IS NOT NULL AND trip_payment_id IS NULL));

DROP INDEX balances.host_earnings_claim_uq;
CREATE UNIQUE INDEX host_earnings_claim_uq ON balances.host_earnings (claim_id, kind) WHERE claim_id IS NOT NULL;
