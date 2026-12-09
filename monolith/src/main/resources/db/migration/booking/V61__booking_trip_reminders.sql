-- Trip reminders: when the renter and host were reminded the day before the pick-up and the day before the return
-- (PickUpReminderIssued, ReturnReminderIssued). NULL until reminded, so each booking is reminded once.
ALTER TABLE booking.bookings
    ADD COLUMN pick_up_reminded_at TIMESTAMP(6),
    ADD COLUMN return_reminded_at  TIMESTAMP(6);

ALTER TABLE booking.bookings_aud
    ADD COLUMN pick_up_reminded_at TIMESTAMP(6),
    ADD COLUMN return_reminded_at  TIMESTAMP(6);

CREATE INDEX bookings_pick_up_reminder_idx ON booking.bookings (status, start_date) WHERE pick_up_reminded_at IS NULL;
CREATE INDEX bookings_return_reminder_idx ON booking.bookings (status, end_date) WHERE return_reminded_at IS NULL;
