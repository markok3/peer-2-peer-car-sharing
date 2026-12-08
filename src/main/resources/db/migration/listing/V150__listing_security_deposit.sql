-- Security deposit v1 (docs/payments/security-deposit-v1-plan.md): what renters leave on their card while they have
-- the car, chosen by the host per car (whole amounts from 50 to 3,000 in the car's currency). NULL: no deposit (every
-- listing from before).
ALTER TABLE listing.listings
    ADD COLUMN security_deposit_amount   NUMERIC(10, 2),
    ADD COLUMN security_deposit_currency VARCHAR(3);

ALTER TABLE listing.listings_aud
    ADD COLUMN security_deposit_amount   NUMERIC(10, 2),
    ADD COLUMN security_deposit_currency VARCHAR(3);
