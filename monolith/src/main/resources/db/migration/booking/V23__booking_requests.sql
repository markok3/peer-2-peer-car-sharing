-- Booking requests (booking plan v5): a request holds no dates; the host answers before response_deadline or it
-- expires. Declined requests keep why (DECLINED_BY_HOST or DATES_TAKEN) and the host's optional message.
ALTER TABLE booking.bookings
    ADD COLUMN response_deadline TIMESTAMP(6),
    ADD COLUMN decline_reason    VARCHAR(20),
    ADD COLUMN decline_message   VARCHAR(500);

ALTER TABLE booking.bookings_aud
    ADD COLUMN response_deadline TIMESTAMP(6),
    ADD COLUMN decline_reason    VARCHAR(20),
    ADD COLUMN decline_message   VARCHAR(500);

-- The expiry job looks for open requests past their deadline; accepting looks for a car's open requests.
CREATE INDEX bookings_request_deadline_idx ON booking.bookings (status, response_deadline);
CREATE INDEX bookings_listing_status_idx ON booking.bookings (listing_id, status);
