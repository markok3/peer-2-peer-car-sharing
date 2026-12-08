-- Context map decisions v1: Trip inspections keeps its own copy of each booked trip, filled from Booking's events,
-- instead of asking Booking (booking.Trips) when an inspection opens. Booking stays upstream; Inspections never asks back.
CREATE TABLE inspections.trips
(
    id                UUID         NOT NULL PRIMARY KEY,
    listing_id        UUID         NOT NULL,
    renter_id         UUID         NOT NULL,
    host_id           UUID         NOT NULL,
    start_date        DATE         NOT NULL,
    end_date          DATE         NOT NULL,
    early_return_date DATE,
    status            VARCHAR(20)  NOT NULL,
    delivery          VARCHAR(10),
    created_at        TIMESTAMP(6) NOT NULL,
    created_by        VARCHAR(100) NOT NULL,
    updated_at        TIMESTAMP(6),
    updated_by        VARCHAR(100),
    deleted           BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at        TIMESTAMP(6),
    version           BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT trips_status_chk CHECK (status IN ('NOT_CONFIRMED', 'UPCOMING', 'UNDER_WAY', 'ENDED')),
    CONSTRAINT trips_delivery_chk CHECK (delivery IS NULL OR delivery IN ('ADDRESS', 'AIRPORT'))
);

CREATE TABLE inspections.trips_aud
(
    rev               BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype           SMALLINT,
    id                UUID   NOT NULL,
    listing_id        UUID,
    renter_id         UUID,
    host_id           UUID,
    start_date        DATE,
    end_date          DATE,
    early_return_date DATE,
    status            VARCHAR(20),
    delivery          VARCHAR(10),
    created_at        TIMESTAMP(6),
    created_by        VARCHAR(100),
    updated_at        TIMESTAMP(6),
    updated_by        VARCHAR(100),
    deleted           BOOLEAN,
    deleted_at        TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

-- One-time fill for trips confirmed before this version (their BookingConfirmed was handled before the listener
-- existed). The only read of another module's schema, done once at the moment the copy is introduced, like the move
-- out of the old accounts schema (V7); from now on only Booking's events change this table.
INSERT INTO inspections.trips (id, listing_id, renter_id, host_id, start_date, end_date, early_return_date, status,
                               delivery, created_at, created_by)
SELECT b.id,
       b.listing_id,
       b.renter_id,
       b.host_id,
       b.start_date,
       b.end_date,
       CASE WHEN b.early_return_status = 'ACCEPTED' THEN b.early_return_date END,
       CASE b.status
           WHEN 'CONFIRMED' THEN 'UPCOMING'
           WHEN 'IN_PROGRESS' THEN 'UNDER_WAY'
           WHEN 'COMPLETED' THEN 'ENDED'
           ELSE 'NOT_CONFIRMED'
           END,
       CASE
           WHEN b.delivery_address IS NULL THEN NULL
           WHEN b.delivery_airport_code IS NOT NULL THEN 'AIRPORT'
           ELSE 'ADDRESS'
           END,
       now(),
       'SYSTEM'
FROM booking.bookings b
WHERE b.deleted = false
  AND b.status IN ('CONFIRMED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED');
