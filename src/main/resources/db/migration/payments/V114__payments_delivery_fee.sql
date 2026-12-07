-- Delivery v1 (docs/booking/delivery-v1-research-and-plan.md): a trip payment remembers which part of its amount is
-- the delivery fee (always paid back when the trip is cancelled) and the place it was quoted for, so Booking places
-- the booking only with a hold for the same place. 0 / NULL: no delivery (every payment from before).
ALTER TABLE payments.trip_payments
    ADD COLUMN delivery_fee_minor    BIGINT NOT NULL DEFAULT 0 CHECK (delivery_fee_minor >= 0),
    ADD COLUMN delivery_airport_code VARCHAR(3),
    ADD COLUMN delivery_address      VARCHAR(300),
    ADD COLUMN delivery_latitude     DOUBLE PRECISION,
    ADD COLUMN delivery_longitude    DOUBLE PRECISION;

ALTER TABLE payments.trip_payments_aud
    ADD COLUMN delivery_fee_minor    BIGINT,
    ADD COLUMN delivery_airport_code VARCHAR(3),
    ADD COLUMN delivery_address      VARCHAR(300),
    ADD COLUMN delivery_latitude     DOUBLE PRECISION,
    ADD COLUMN delivery_longitude    DOUBLE PRECISION;
