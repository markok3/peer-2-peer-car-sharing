-- Payments plan v3, slice 2: a booking keeps the renter's payment hold (Payments) it was placed with. One hold pays
-- for one booking. Bookings from before have NULL.
ALTER TABLE booking.bookings
    ADD COLUMN payment_authorization_id UUID;

CREATE UNIQUE INDEX bookings_payment_authorization_uq
    ON booking.bookings (payment_authorization_id)
    WHERE payment_authorization_id IS NOT NULL;

ALTER TABLE booking.bookings_aud
    ADD COLUMN payment_authorization_id UUID;
