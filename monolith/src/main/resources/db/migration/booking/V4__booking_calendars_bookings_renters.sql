CREATE TABLE booking.renters
(
    id                  UUID                        NOT NULL PRIMARY KEY,
    license_valid_until DATE,
    active              BOOLEAN                     NOT NULL,
    created_at          TIMESTAMP(6) NOT NULL,
    created_by          VARCHAR(100)                NOT NULL,
    updated_at          TIMESTAMP(6),
    updated_by          VARCHAR(100),
    deleted             BOOLEAN                     NOT NULL DEFAULT FALSE,
    deleted_at          TIMESTAMP(6),
    version             BIGINT                      NOT NULL DEFAULT 0
);

-- One calendar per listing (listing_id is Listing's id, referenced by value only: no cross-schema foreign key).
CREATE TABLE booking.car_calendars
(
    listing_id           UUID                        NOT NULL PRIMARY KEY,
    host_id              UUID                        NOT NULL,
    daily_price_amount   NUMERIC(10, 2)              NOT NULL,
    daily_price_currency VARCHAR(3)                  NOT NULL,
    bookable             BOOLEAN                     NOT NULL,
    created_at           TIMESTAMP(6) NOT NULL,
    created_by           VARCHAR(100)                NOT NULL,
    updated_at           TIMESTAMP(6),
    updated_by           VARCHAR(100),
    deleted              BOOLEAN                     NOT NULL DEFAULT FALSE,
    deleted_at           TIMESTAMP(6),
    version              BIGINT                      NOT NULL DEFAULT 0
);

-- Reservations are never removed; released ones have active = false.
CREATE TABLE booking.calendar_reservations
(
    booking_id UUID                        NOT NULL PRIMARY KEY,
    listing_id UUID                        NOT NULL REFERENCES booking.car_calendars (listing_id),
    start_date DATE                        NOT NULL,
    end_date   DATE                        NOT NULL,
    active     BOOLEAN                     NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    created_by VARCHAR(100)                NOT NULL,
    updated_at TIMESTAMP(6),
    updated_by VARCHAR(100),
    deleted    BOOLEAN                     NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP(6),
    version    BIGINT                      NOT NULL DEFAULT 0,
    CHECK (end_date > start_date)
);
CREATE INDEX calendar_reservations_listing_idx ON booking.calendar_reservations (listing_id, start_date);

CREATE TABLE booking.bookings
(
    id                   UUID                        NOT NULL PRIMARY KEY,
    listing_id           UUID                        NOT NULL,
    renter_id            UUID                        NOT NULL,
    host_id              UUID                        NOT NULL,
    start_date           DATE                        NOT NULL,
    end_date             DATE                        NOT NULL,
    total_price_amount   NUMERIC(12, 2)              NOT NULL,
    total_price_currency VARCHAR(3)                  NOT NULL,
    status               VARCHAR(20)                 NOT NULL,
    created_at           TIMESTAMP(6) NOT NULL,
    created_by           VARCHAR(100)                NOT NULL,
    updated_at           TIMESTAMP(6),
    updated_by           VARCHAR(100),
    deleted              BOOLEAN                     NOT NULL DEFAULT FALSE,
    deleted_at           TIMESTAMP(6),
    version              BIGINT                      NOT NULL DEFAULT 0,
    CHECK (end_date > start_date)
);
CREATE INDEX bookings_renter_idx ON booking.bookings (renter_id);
CREATE INDEX bookings_host_idx ON booking.bookings (host_id);
CREATE INDEX bookings_listing_idx ON booking.bookings (listing_id);

CREATE TABLE audit.renters_aud
(
    rev                 BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype             SMALLINT,
    id                  UUID   NOT NULL,
    license_valid_until DATE,
    active              BOOLEAN,
    created_at          TIMESTAMP(6),
    created_by          VARCHAR(100),
    updated_at          TIMESTAMP(6),
    updated_by          VARCHAR(100),
    deleted             BOOLEAN,
    deleted_at          TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

CREATE TABLE audit.car_calendars_aud
(
    rev                  BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype              SMALLINT,
    listing_id           UUID   NOT NULL,
    host_id              UUID,
    daily_price_amount   NUMERIC(10, 2),
    daily_price_currency VARCHAR(3),
    bookable             BOOLEAN,
    created_at           TIMESTAMP(6),
    created_by           VARCHAR(100),
    updated_at           TIMESTAMP(6),
    updated_by           VARCHAR(100),
    deleted              BOOLEAN,
    deleted_at           TIMESTAMP(6),
    PRIMARY KEY (rev, listing_id)
);

CREATE TABLE audit.calendar_reservations_aud
(
    rev        BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype    SMALLINT,
    booking_id UUID   NOT NULL,
    listing_id UUID,
    start_date DATE,
    end_date   DATE,
    active     BOOLEAN,
    created_at TIMESTAMP(6),
    created_by VARCHAR(100),
    updated_at TIMESTAMP(6),
    updated_by VARCHAR(100),
    deleted    BOOLEAN,
    deleted_at TIMESTAMP(6),
    PRIMARY KEY (rev, booking_id)
);

CREATE TABLE audit.bookings_aud
(
    rev                  BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype              SMALLINT,
    id                   UUID   NOT NULL,
    listing_id           UUID,
    renter_id            UUID,
    host_id              UUID,
    start_date           DATE,
    end_date             DATE,
    total_price_amount   NUMERIC(12, 2),
    total_price_currency VARCHAR(3),
    status               VARCHAR(20),
    created_at           TIMESTAMP(6),
    created_by           VARCHAR(100),
    updated_at           TIMESTAMP(6),
    updated_by           VARCHAR(100),
    deleted              BOOLEAN,
    deleted_at           TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);
