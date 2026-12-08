-- Security deposit v1 (docs/payments/security-deposit-v1-plan.md): Booking's copy of the deposit a car asks for (from
-- Listing's events) and the deposit each booking was booked with. NULL: no deposit.
ALTER TABLE booking.car_calendars
    ADD COLUMN security_deposit_amount   NUMERIC(10, 2),
    ADD COLUMN security_deposit_currency VARCHAR(3);

ALTER TABLE booking.car_calendars_aud
    ADD COLUMN security_deposit_amount   NUMERIC(10, 2),
    ADD COLUMN security_deposit_currency VARCHAR(3);

ALTER TABLE booking.bookings
    ADD COLUMN security_deposit_amount   NUMERIC(10, 2),
    ADD COLUMN security_deposit_currency VARCHAR(3);

ALTER TABLE booking.bookings_aud
    ADD COLUMN security_deposit_amount   NUMERIC(10, 2),
    ADD COLUMN security_deposit_currency VARCHAR(3);
