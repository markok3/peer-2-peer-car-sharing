-- Delivery v1 (docs/booking/delivery-v1-research-and-plan.md): the host may deliver the car to the renter's address
-- within a radius (fees: base, per km, free from N days) and hand it over at airports (one JSON entry per airport,
-- with the host's fee, handover and instructions). delivery_airport_codes (",SKP,OHD,") lets search find the cars
-- handed over at an airport. All NULL: the car is not delivered (every listing from before).
ALTER TABLE listing.listings
    ADD COLUMN delivery_radius_km           INTEGER,
    ADD COLUMN delivery_base_fee_amount     NUMERIC(10, 2),
    ADD COLUMN delivery_base_fee_currency   VARCHAR(3),
    ADD COLUMN delivery_fee_per_km_amount   NUMERIC(10, 2),
    ADD COLUMN delivery_fee_per_km_currency VARCHAR(3),
    ADD COLUMN delivery_free_from_days      INTEGER,
    ADD COLUMN airport_deliveries           JSONB,
    ADD COLUMN delivery_airport_codes       VARCHAR(100);

ALTER TABLE listing.listings_aud
    ADD COLUMN delivery_radius_km           INTEGER,
    ADD COLUMN delivery_base_fee_amount     NUMERIC(10, 2),
    ADD COLUMN delivery_base_fee_currency   VARCHAR(3),
    ADD COLUMN delivery_fee_per_km_amount   NUMERIC(10, 2),
    ADD COLUMN delivery_fee_per_km_currency VARCHAR(3),
    ADD COLUMN delivery_free_from_days      INTEGER,
    ADD COLUMN airport_deliveries           JSONB,
    ADD COLUMN delivery_airport_codes       VARCHAR(100);

CREATE INDEX idx_listings_delivery_airport_codes ON listing.listings (delivery_airport_codes)
    WHERE delivery_airport_codes IS NOT NULL;
