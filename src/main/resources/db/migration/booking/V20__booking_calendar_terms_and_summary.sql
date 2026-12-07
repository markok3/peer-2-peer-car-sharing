-- Booking's copy of the host's booking terms and of the car's summary (booking plan v5), from Listing's events.
-- Calendars opened before this keep NULL terms (the standard terms apply: instant, 24 h notice, 1 to 30 days) until
-- Listing publishes the car again; their summary stays NULL until the car's details change or it is listed again.
ALTER TABLE booking.car_calendars
    ADD COLUMN booking_mode         VARCHAR(20),
    ADD COLUMN advance_notice_hours BIGINT,
    ADD COLUMN min_trip_days        INTEGER,
    ADD COLUMN max_trip_days        INTEGER,
    ADD COLUMN car_name             VARCHAR(200),
    ADD COLUMN thumbnail_url        VARCHAR(1000),
    ADD COLUMN city                 VARCHAR(100),
    ADD COLUMN pickup_address       VARCHAR(300);

ALTER TABLE booking.car_calendars_aud
    ADD COLUMN booking_mode         VARCHAR(20),
    ADD COLUMN advance_notice_hours BIGINT,
    ADD COLUMN min_trip_days        INTEGER,
    ADD COLUMN max_trip_days        INTEGER,
    ADD COLUMN car_name             VARCHAR(200),
    ADD COLUMN thumbnail_url        VARCHAR(1000),
    ADD COLUMN city                 VARCHAR(100),
    ADD COLUMN pickup_address       VARCHAR(300);
