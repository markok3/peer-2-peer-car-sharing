-- Ending a trip early v2 (docs/booking/early-return-v2-refund-on-return.md): an accepted early return ends as RETURNED
-- (the trip ended on the agreed day, refund sent) or MISSED (the day passed with the trip under way, no refund).
ALTER TABLE booking.bookings
    DROP CONSTRAINT bookings_early_return_status_chk,
    ADD CONSTRAINT bookings_early_return_status_chk CHECK (early_return_status IS NULL OR early_return_status IN
        ('REQUESTED', 'ACCEPTED', 'DECLINED', 'WITHDRAWN', 'LAPSED', 'RETURNED', 'MISSED'));
