-- Support v6, slice 2: a case may be about a car (a host's own car, or any car for staff), named as Listing named it
-- when the case was opened.
ALTER TABLE support.cases
    ADD COLUMN listing_id       UUID,
    ADD COLUMN listing_car_name VARCHAR(200);
CREATE INDEX cases_listing_idx ON support.cases (listing_id) WHERE listing_id IS NOT NULL;
CREATE INDEX cases_trip_booking_idx ON support.cases (trip_booking_id) WHERE trip_booking_id IS NOT NULL;

ALTER TABLE support.cases_aud
    ADD COLUMN listing_id       UUID,
    ADD COLUMN listing_car_name VARCHAR(200);
