-- Payments plan v3, slice 5: a charged trip payment keeps the charged money at the provider (opaque, charge_ref).
-- Balances uses it as the source of the host's payout, so a payout never waits for the platform's own balance.
ALTER TABLE payments.trip_payments
    ADD COLUMN charge_ref VARCHAR(255);

ALTER TABLE payments.trip_payments_aud
    ADD COLUMN charge_ref VARCHAR(255);
