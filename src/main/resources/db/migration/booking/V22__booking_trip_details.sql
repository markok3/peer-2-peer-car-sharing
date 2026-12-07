-- A booking keeps how it was booked, when, the car as it was and the daily price (booking plan v5, trip page).
-- Bookings made before stay with NULL in these columns.
ALTER TABLE booking.bookings
    ADD COLUMN booking_mode         VARCHAR(20),
    ADD COLUMN placed_at            TIMESTAMP(6),
    ADD COLUMN car_name             VARCHAR(200),
    ADD COLUMN car_thumbnail_url    VARCHAR(1000),
    ADD COLUMN car_city             VARCHAR(100),
    ADD COLUMN car_pickup_address   VARCHAR(300),
    ADD COLUMN renter_first_name    VARCHAR(100),
    ADD COLUMN daily_price_amount   NUMERIC(10, 2),
    ADD COLUMN daily_price_currency VARCHAR(3);

ALTER TABLE booking.bookings_aud
    ADD COLUMN booking_mode         VARCHAR(20),
    ADD COLUMN placed_at            TIMESTAMP(6),
    ADD COLUMN car_name             VARCHAR(200),
    ADD COLUMN car_thumbnail_url    VARCHAR(1000),
    ADD COLUMN car_city             VARCHAR(100),
    ADD COLUMN car_pickup_address   VARCHAR(300),
    ADD COLUMN renter_first_name    VARCHAR(100),
    ADD COLUMN daily_price_amount   NUMERIC(10, 2),
    ADD COLUMN daily_price_currency VARCHAR(3);
