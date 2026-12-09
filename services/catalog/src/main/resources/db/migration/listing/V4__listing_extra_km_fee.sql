-- Extra mileage v1 (docs/payments/extra-mileage-v1-charge-and-dispute.md): a car with a daily kilometre limit also
-- has a fee per kilometre over the trip's allowance. Cars that already had a limit get 0.25 in their currency, the
-- fee hosts are offered by default; hosts change it on the car's Mileage page.
ALTER TABLE listing.listings
    ADD COLUMN extra_km_fee_amount numeric(10, 2),
    ADD COLUMN extra_km_fee_currency character varying(3);

ALTER TABLE listing.listings_aud
    ADD COLUMN extra_km_fee_amount numeric(10, 2),
    ADD COLUMN extra_km_fee_currency character varying(3);

UPDATE listing.listings
SET extra_km_fee_amount   = 0.25,
    extra_km_fee_currency = COALESCE(daily_price_currency, 'EUR')
WHERE daily_mileage_limit IS NOT NULL;

ALTER TABLE listing.listings
    ADD CONSTRAINT listings_extra_km_fee_with_limit
        CHECK ((daily_mileage_limit IS NULL) = (extra_km_fee_amount IS NULL));
