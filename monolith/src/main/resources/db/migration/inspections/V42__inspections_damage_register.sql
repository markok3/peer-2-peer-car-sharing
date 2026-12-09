-- Car damage register (docs/inspections/damage-register-v1-plan.md): damage renters report in inspections is kept on
-- the car; later renters confirm it is still there; the host marks it repaired (kept, status REPAIRED, never deleted).

ALTER TABLE inspections.trip_inspections
    ADD COLUMN listing_id             UUID,
    ADD COLUMN still_there_damage_ids JSONB NOT NULL DEFAULT '[]',
    ADD COLUMN new_damages            JSONB NOT NULL DEFAULT '[]';
COMMENT ON COLUMN inspections.trip_inspections.damage_description IS
    'No longer used: each new damage has its own note (column new_damages). Kept so that old rows are not lost.';

ALTER TABLE inspections.trip_inspections_aud
    ADD COLUMN listing_id             UUID,
    ADD COLUMN still_there_damage_ids JSONB,
    ADD COLUMN new_damages            JSONB;

CREATE TABLE inspections.car_damages
(
    id                        UUID         NOT NULL PRIMARY KEY,
    listing_id                UUID         NOT NULL,
    host_id                   UUID         NOT NULL,
    reported_by               UUID         NOT NULL,
    reported_in_inspection_id UUID         NOT NULL,
    booking_id                UUID         NOT NULL,
    reported_at_stage         VARCHAR(20)  NOT NULL,
    description               VARCHAR(500),
    photos                    JSONB        NOT NULL DEFAULT '[]',
    reported_at               TIMESTAMP(6) NOT NULL,
    status                    VARCHAR(20)  NOT NULL,
    times_seen_again          INTEGER      NOT NULL DEFAULT 0,
    last_seen_at              TIMESTAMP(6),
    last_seen_inspection_id   UUID,
    repaired_at               TIMESTAMP(6),
    repair_note               VARCHAR(500),
    created_at                TIMESTAMP(6) NOT NULL,
    created_by                VARCHAR(100) NOT NULL,
    updated_at                TIMESTAMP(6),
    updated_by                VARCHAR(100),
    deleted                   BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at                TIMESTAMP(6),
    version                   BIGINT       NOT NULL DEFAULT 0
);
CREATE INDEX car_damages_listing_idx ON inspections.car_damages (listing_id, status, reported_at DESC);
CREATE INDEX car_damages_reported_by_idx ON inspections.car_damages (reported_by);

CREATE TABLE inspections.car_damages_aud
(
    rev                       BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype                   SMALLINT,
    id                        UUID   NOT NULL,
    listing_id                UUID,
    host_id                   UUID,
    reported_by               UUID,
    reported_in_inspection_id UUID,
    booking_id                UUID,
    reported_at_stage         VARCHAR(20),
    description               VARCHAR(500),
    photos                    JSONB,
    reported_at               TIMESTAMP(6),
    status                    VARCHAR(20),
    times_seen_again          INTEGER,
    last_seen_at              TIMESTAMP(6),
    last_seen_inspection_id   UUID,
    repaired_at               TIMESTAMP(6),
    repair_note               VARCHAR(500),
    created_at                TIMESTAMP(6),
    created_by                VARCHAR(100),
    updated_at                TIMESTAMP(6),
    updated_by                VARCHAR(100),
    deleted                   BOOLEAN,
    deleted_at                TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);
