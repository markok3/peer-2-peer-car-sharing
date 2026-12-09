-- Module inspections: its tables, their _aud history tables, indexes, constraints and triggers.
-- Baseline of the microservices branch (migration step 1, docs/architecture/migration-step-1-monorepo-v1.md):
-- the whole inspections schema in one file, so it moves to its service as it is.
-- It is the schema the old migrations V1..V167 built, taken from a database that ran all of them. Their
-- history and the reasons behind each column stay in Git (tag v1-modular-monolith and the step-0b merge).

CREATE SCHEMA inspections;

CREATE TABLE inspections.car_damages (
    id uuid NOT NULL,
    listing_id uuid NOT NULL,
    host_id uuid NOT NULL,
    reported_by uuid NOT NULL,
    reported_in_inspection_id uuid NOT NULL,
    booking_id uuid NOT NULL,
    reported_at_stage character varying(20) NOT NULL,
    description character varying(500),
    photos jsonb DEFAULT '[]'::jsonb NOT NULL,
    reported_at timestamp(6) without time zone NOT NULL,
    status character varying(20) NOT NULL,
    times_seen_again integer DEFAULT 0 NOT NULL,
    last_seen_at timestamp(6) without time zone,
    last_seen_inspection_id uuid,
    repaired_at timestamp(6) without time zone,
    repair_note character varying(500),
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE inspections.car_damages_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    listing_id uuid,
    host_id uuid,
    reported_by uuid,
    reported_in_inspection_id uuid,
    booking_id uuid,
    reported_at_stage character varying(20),
    description character varying(500),
    photos jsonb,
    reported_at timestamp(6) without time zone,
    status character varying(20),
    times_seen_again integer,
    last_seen_at timestamp(6) without time zone,
    last_seen_inspection_id uuid,
    repaired_at timestamp(6) without time zone,
    repair_note character varying(500),
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE inspections.renter_images (
    id uuid NOT NULL,
    renter_id uuid NOT NULL,
    spec_version integer NOT NULL,
    thumbnail_url character varying(1000) NOT NULL,
    small_url character varying(1000) NOT NULL,
    medium_url character varying(1000) NOT NULL,
    large_url character varying(1000) NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE inspections.renter_images_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    renter_id uuid,
    spec_version integer,
    thumbnail_url character varying(1000),
    small_url character varying(1000),
    medium_url character varying(1000),
    large_url character varying(1000),
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE inspections.trip_inspections (
    id uuid NOT NULL,
    booking_id uuid NOT NULL,
    stage character varying(20) NOT NULL,
    renter_id uuid NOT NULL,
    host_id uuid NOT NULL,
    status character varying(20) NOT NULL,
    photos jsonb DEFAULT '[]'::jsonb NOT NULL,
    odometer_km integer,
    fuel_level_eighths integer,
    odometer_at_pick_up_km integer,
    damage_found boolean,
    damage_description character varying(500),
    started_at timestamp(6) without time zone NOT NULL,
    completed_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    listing_id uuid,
    still_there_damage_ids jsonb DEFAULT '[]'::jsonb NOT NULL,
    new_damages jsonb DEFAULT '[]'::jsonb NOT NULL,
    trip_delivery character varying(10),
    parking_latitude double precision,
    parking_longitude double precision,
    parking_note character varying(500)
);

COMMENT ON COLUMN inspections.trip_inspections.damage_description IS 'No longer used: each new damage has its own note (column new_damages). Kept so that old rows are not lost.';

CREATE TABLE inspections.trip_inspections_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    booking_id uuid,
    stage character varying(20),
    renter_id uuid,
    host_id uuid,
    status character varying(20),
    photos jsonb,
    odometer_km integer,
    fuel_level_eighths integer,
    odometer_at_pick_up_km integer,
    damage_found boolean,
    damage_description character varying(500),
    started_at timestamp(6) without time zone,
    completed_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone,
    listing_id uuid,
    still_there_damage_ids jsonb,
    new_damages jsonb,
    trip_delivery character varying(10),
    parking_latitude double precision,
    parking_longitude double precision,
    parking_note character varying(500)
);

CREATE TABLE inspections.trips (
    id uuid NOT NULL,
    listing_id uuid NOT NULL,
    renter_id uuid NOT NULL,
    host_id uuid NOT NULL,
    start_date date NOT NULL,
    end_date date NOT NULL,
    early_return_date date,
    status character varying(20) NOT NULL,
    delivery character varying(10),
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT trips_delivery_chk CHECK (((delivery IS NULL) OR ((delivery)::text = ANY ((ARRAY['ADDRESS'::character varying, 'AIRPORT'::character varying])::text[])))),
    CONSTRAINT trips_status_chk CHECK (((status)::text = ANY ((ARRAY['NOT_CONFIRMED'::character varying, 'UPCOMING'::character varying, 'UNDER_WAY'::character varying, 'ENDED'::character varying])::text[])))
);

CREATE TABLE inspections.trips_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    listing_id uuid,
    renter_id uuid,
    host_id uuid,
    start_date date,
    end_date date,
    early_return_date date,
    status character varying(20),
    delivery character varying(10),
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

ALTER TABLE ONLY inspections.car_damages_aud
    ADD CONSTRAINT car_damages_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY inspections.car_damages
    ADD CONSTRAINT car_damages_pkey PRIMARY KEY (id);

ALTER TABLE ONLY inspections.renter_images_aud
    ADD CONSTRAINT renter_images_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY inspections.renter_images
    ADD CONSTRAINT renter_images_pkey PRIMARY KEY (id);

ALTER TABLE ONLY inspections.trip_inspections_aud
    ADD CONSTRAINT trip_inspections_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY inspections.trip_inspections
    ADD CONSTRAINT trip_inspections_one_per_stage UNIQUE (booking_id, stage);

ALTER TABLE ONLY inspections.trip_inspections
    ADD CONSTRAINT trip_inspections_pkey PRIMARY KEY (id);

ALTER TABLE ONLY inspections.trips_aud
    ADD CONSTRAINT trips_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY inspections.trips
    ADD CONSTRAINT trips_pkey PRIMARY KEY (id);

CREATE INDEX car_damages_booking_idx ON inspections.car_damages USING btree (booking_id);

CREATE INDEX car_damages_listing_idx ON inspections.car_damages USING btree (listing_id, status, reported_at DESC);

CREATE INDEX car_damages_reported_by_idx ON inspections.car_damages USING btree (reported_by);

CREATE INDEX renter_images_renter_idx ON inspections.renter_images USING btree (renter_id);

CREATE INDEX trip_inspections_host_idx ON inspections.trip_inspections USING btree (host_id);

CREATE INDEX trip_inspections_renter_idx ON inspections.trip_inspections USING btree (renter_id);

ALTER TABLE ONLY inspections.car_damages_aud
    ADD CONSTRAINT car_damages_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY inspections.renter_images_aud
    ADD CONSTRAINT renter_images_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY inspections.trip_inspections_aud
    ADD CONSTRAINT trip_inspections_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY inspections.trips_aud
    ADD CONSTRAINT trips_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);
