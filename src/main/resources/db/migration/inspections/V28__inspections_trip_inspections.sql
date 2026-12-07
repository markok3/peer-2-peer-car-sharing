-- Trip inspections (docs/inspections/trip-inspection-v1-scenarios.md): the renter's check-in at pick-up and
-- check-out at return. Own schema; booking_id, renter_id and host_id are ids from other modules, never foreign keys.
CREATE SCHEMA IF NOT EXISTS inspections;

CREATE TABLE inspections.trip_inspections
(
    id                     UUID         NOT NULL PRIMARY KEY,
    booking_id             UUID         NOT NULL,
    stage                  VARCHAR(20)  NOT NULL,
    renter_id              UUID         NOT NULL,
    host_id                UUID         NOT NULL,
    status                 VARCHAR(20)  NOT NULL,
    photos                 JSONB        NOT NULL DEFAULT '[]',
    odometer_km            INTEGER,
    fuel_level_eighths     INTEGER,
    odometer_at_pick_up_km INTEGER,
    damage_found           BOOLEAN,
    damage_description     VARCHAR(500),
    started_at             TIMESTAMP(6) NOT NULL,
    completed_at           TIMESTAMP(6),
    created_at             TIMESTAMP(6) NOT NULL,
    created_by             VARCHAR(100) NOT NULL,
    updated_at             TIMESTAMP(6),
    updated_by             VARCHAR(100),
    deleted                BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at             TIMESTAMP(6),
    version                BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT trip_inspections_one_per_stage UNIQUE (booking_id, stage)
);
CREATE INDEX trip_inspections_renter_idx ON inspections.trip_inspections (renter_id);
CREATE INDEX trip_inspections_host_idx ON inspections.trip_inspections (host_id);

CREATE TABLE inspections.trip_inspections_aud
(
    rev                    BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype                SMALLINT,
    id                     UUID   NOT NULL,
    booking_id             UUID,
    stage                  VARCHAR(20),
    renter_id              UUID,
    host_id                UUID,
    status                 VARCHAR(20),
    photos                 JSONB,
    odometer_km            INTEGER,
    fuel_level_eighths     INTEGER,
    odometer_at_pick_up_km INTEGER,
    damage_found           BOOLEAN,
    damage_description     VARCHAR(500),
    started_at             TIMESTAMP(6),
    completed_at           TIMESTAMP(6),
    created_at             TIMESTAMP(6),
    created_by             VARCHAR(100),
    updated_at             TIMESTAMP(6),
    updated_by             VARCHAR(100),
    deleted                BOOLEAN,
    deleted_at             TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

-- Local copy of the public images renters uploaded and Media processed (ImageProcessed): whose they are and their
-- permanent URLs, to check that a renter attaches only their own photos and to show them without calling Media.
CREATE TABLE inspections.renter_images
(
    id            UUID          NOT NULL PRIMARY KEY,
    renter_id     UUID          NOT NULL,
    spec_version  INTEGER       NOT NULL,
    thumbnail_url VARCHAR(1000) NOT NULL,
    small_url     VARCHAR(1000) NOT NULL,
    medium_url    VARCHAR(1000) NOT NULL,
    large_url     VARCHAR(1000) NOT NULL,
    created_at    TIMESTAMP(6)  NOT NULL,
    created_by    VARCHAR(100)  NOT NULL,
    updated_at    TIMESTAMP(6),
    updated_by    VARCHAR(100),
    deleted       BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at    TIMESTAMP(6),
    version       BIGINT        NOT NULL DEFAULT 0
);
CREATE INDEX renter_images_renter_idx ON inspections.renter_images (renter_id);

CREATE TABLE inspections.renter_images_aud
(
    rev           BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype       SMALLINT,
    id            UUID   NOT NULL,
    renter_id     UUID,
    spec_version  INTEGER,
    thumbnail_url VARCHAR(1000),
    small_url     VARCHAR(1000),
    medium_url    VARCHAR(1000),
    large_url     VARCHAR(1000),
    created_at    TIMESTAMP(6),
    created_by    VARCHAR(100),
    updated_at    TIMESTAMP(6),
    updated_by    VARCHAR(100),
    deleted       BOOLEAN,
    deleted_at    TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);
