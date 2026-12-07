-- Host cancellation: a cancelled booking keeps who cancelled (RENTER or HOST), when, why and the optional message to
-- the other side. Older cancelled bookings keep NULLs.
ALTER TABLE booking.bookings
    ADD COLUMN cancelled_by   VARCHAR(10),
    ADD COLUMN cancelled_at   TIMESTAMP(6),
    ADD COLUMN cancel_reason  VARCHAR(30),
    ADD COLUMN cancel_message VARCHAR(500);

ALTER TABLE booking.bookings_aud
    ADD COLUMN cancelled_by   VARCHAR(10),
    ADD COLUMN cancelled_at   TIMESTAMP(6),
    ADD COLUMN cancel_reason  VARCHAR(30),
    ADD COLUMN cancel_message VARCHAR(500);
