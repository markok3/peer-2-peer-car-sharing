-- Delivery v1 (docs/booking/delivery-v1-research-and-plan.md). Booking's copy of how the host delivers the car (from
-- CarListed / ListingDeliveryChanged): to addresses within a radius, and airport handovers (JSON). Each booking keeps
-- the delivery it was booked with (address or airport, pin, distance, fee); the fee is part of total_price.
-- NULL everywhere: no delivery (every calendar and booking from before).
ALTER TABLE booking.car_calendars
    ADD COLUMN delivery_radius_km           INTEGER,
    ADD COLUMN delivery_base_fee_amount     NUMERIC(10, 2),
    ADD COLUMN delivery_base_fee_currency   VARCHAR(3),
    ADD COLUMN delivery_fee_per_km_amount   NUMERIC(10, 2),
    ADD COLUMN delivery_fee_per_km_currency VARCHAR(3),
    ADD COLUMN delivery_free_from_days      INTEGER,
    ADD COLUMN airport_deliveries           JSONB;

ALTER TABLE booking.car_calendars_aud
    ADD COLUMN delivery_radius_km           INTEGER,
    ADD COLUMN delivery_base_fee_amount     NUMERIC(10, 2),
    ADD COLUMN delivery_base_fee_currency   VARCHAR(3),
    ADD COLUMN delivery_fee_per_km_amount   NUMERIC(10, 2),
    ADD COLUMN delivery_fee_per_km_currency VARCHAR(3),
    ADD COLUMN delivery_free_from_days      INTEGER,
    ADD COLUMN airport_deliveries           JSONB;

ALTER TABLE booking.bookings
    ADD COLUMN delivery_airport_code VARCHAR(3),
    ADD COLUMN delivery_address      VARCHAR(300),
    ADD COLUMN delivery_latitude     DOUBLE PRECISION,
    ADD COLUMN delivery_longitude    DOUBLE PRECISION,
    ADD COLUMN delivery_distance_km  INTEGER,
    ADD COLUMN delivery_fee_amount   NUMERIC(10, 2),
    ADD COLUMN delivery_fee_currency VARCHAR(3),
    ADD COLUMN delivery_handover     VARCHAR(30),
    ADD COLUMN delivery_instructions VARCHAR(500);

ALTER TABLE booking.bookings_aud
    ADD COLUMN delivery_airport_code VARCHAR(3),
    ADD COLUMN delivery_address      VARCHAR(300),
    ADD COLUMN delivery_latitude     DOUBLE PRECISION,
    ADD COLUMN delivery_longitude    DOUBLE PRECISION,
    ADD COLUMN delivery_distance_km  INTEGER,
    ADD COLUMN delivery_fee_amount   NUMERIC(10, 2),
    ADD COLUMN delivery_fee_currency VARCHAR(3),
    ADD COLUMN delivery_handover     VARCHAR(30),
    ADD COLUMN delivery_instructions VARCHAR(500);
