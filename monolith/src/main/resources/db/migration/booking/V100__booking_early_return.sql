-- Ending a trip early v1 (docs/booking/early-return-v1-research-and-plan.md): the renter's latest request to return
-- the car before the booked return day, and the host's answer (value object EarlyReturn). All NULL when the renter
-- never asked; earlier requests of a trip stay in bookings_aud.
ALTER TABLE booking.bookings
    ADD COLUMN early_return_date            DATE,
    ADD COLUMN early_return_booked_end_date DATE,
    ADD COLUMN early_return_status          VARCHAR(20),
    ADD COLUMN early_return_requested_at    TIMESTAMP(6),
    ADD COLUMN early_return_renter_message  VARCHAR(500),
    ADD COLUMN early_return_answered_at     TIMESTAMP(6),
    ADD COLUMN early_return_host_message    VARCHAR(500),
    ADD COLUMN early_return_refund_amount   NUMERIC(12, 2),
    ADD COLUMN early_return_refund_currency VARCHAR(3);

ALTER TABLE booking.bookings
    ADD CONSTRAINT bookings_early_return_status_chk CHECK (early_return_status IS NULL OR early_return_status IN
        ('REQUESTED', 'ACCEPTED', 'DECLINED', 'WITHDRAWN', 'LAPSED')),
    ADD CONSTRAINT bookings_early_return_refund_chk CHECK (early_return_refund_amount IS NULL
        OR early_return_refund_amount >= 0);

ALTER TABLE booking.bookings_aud
    ADD COLUMN early_return_date            DATE,
    ADD COLUMN early_return_booked_end_date DATE,
    ADD COLUMN early_return_status          VARCHAR(20),
    ADD COLUMN early_return_requested_at    TIMESTAMP(6),
    ADD COLUMN early_return_renter_message  VARCHAR(500),
    ADD COLUMN early_return_answered_at     TIMESTAMP(6),
    ADD COLUMN early_return_host_message    VARCHAR(500),
    ADD COLUMN early_return_refund_amount   NUMERIC(12, 2),
    ADD COLUMN early_return_refund_currency VARCHAR(3);
