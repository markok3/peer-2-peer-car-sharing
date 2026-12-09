-- Map location v1 (docs/listing/map-location-v1-research-and-plan.md): Booking's copy of the car's pick-up spot gets
-- the host's pin and instructions (from CarListed / ListingSummaryChanged), and each booking keeps them as booked.
-- Calendars and bookings from before stay NULL until Listing publishes the car's summary again (trips booked before
-- show the address only).
ALTER TABLE booking.car_calendars
    ADD COLUMN pickup_latitude     DOUBLE PRECISION,
    ADD COLUMN pickup_longitude    DOUBLE PRECISION,
    ADD COLUMN pickup_instructions VARCHAR(500);

ALTER TABLE booking.car_calendars_aud
    ADD COLUMN pickup_latitude     DOUBLE PRECISION,
    ADD COLUMN pickup_longitude    DOUBLE PRECISION,
    ADD COLUMN pickup_instructions VARCHAR(500);

ALTER TABLE booking.bookings
    ADD COLUMN car_pickup_latitude     DOUBLE PRECISION,
    ADD COLUMN car_pickup_longitude    DOUBLE PRECISION,
    ADD COLUMN car_pickup_instructions VARCHAR(500);

ALTER TABLE booking.bookings_aud
    ADD COLUMN car_pickup_latitude     DOUBLE PRECISION,
    ADD COLUMN car_pickup_longitude    DOUBLE PRECISION,
    ADD COLUMN car_pickup_instructions VARCHAR(500);
