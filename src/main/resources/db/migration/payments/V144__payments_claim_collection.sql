-- Damage claims v3 (docs/claims/damage-claims-v3-unpaid-claims-collection.md): collecting unpaid claims.
-- A trip payment remembers the claim terms the renter agreed to at checkout; a claim charge remembers how far its
-- collection went (reminder, overdue, automatic charges, escalation, the protection fund).

ALTER TABLE payments.trip_payments
    ADD COLUMN claim_terms_version     INTEGER,
    ADD COLUMN claim_terms_accepted_at TIMESTAMP(6);

ALTER TABLE payments.trip_payments_aud
    ADD COLUMN claim_terms_version     INTEGER,
    ADD COLUMN claim_terms_accepted_at TIMESTAMP(6);

ALTER TABLE payments.claim_charges
    ADD COLUMN auto_charge_allowed    BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN auto_charge_card_id    UUID,
    ADD COLUMN reminded_at            TIMESTAMP(6),
    ADD COLUMN overdue_at             TIMESTAMP(6),
    ADD COLUMN auto_attempts          INTEGER NOT NULL DEFAULT 0 CHECK (auto_attempts >= 0),
    ADD COLUMN next_auto_charge_at    TIMESTAMP(6),
    ADD COLUMN last_attempt_automatic BOOLEAN NOT NULL DEFAULT FALSE,
    ADD COLUMN escalated_at           TIMESTAMP(6),
    ADD COLUMN covered_at             TIMESTAMP(6);

ALTER TABLE payments.claim_charges_aud
    ADD COLUMN auto_charge_allowed    BOOLEAN,
    ADD COLUMN auto_charge_card_id    UUID,
    ADD COLUMN reminded_at            TIMESTAMP(6),
    ADD COLUMN overdue_at             TIMESTAMP(6),
    ADD COLUMN auto_attempts          INTEGER,
    ADD COLUMN next_auto_charge_at    TIMESTAMP(6),
    ADD COLUMN last_attempt_automatic BOOLEAN,
    ADD COLUMN escalated_at           TIMESTAMP(6),
    ADD COLUMN covered_at             TIMESTAMP(6);

CREATE INDEX claim_charges_unpaid_idx ON payments.claim_charges (status) WHERE status <> 'PAID';
