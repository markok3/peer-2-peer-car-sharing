-- Module favourites: its tables, their _aud history tables, indexes, constraints and triggers.
-- Baseline of the microservices branch (migration step 1, docs/architecture/migration-step-1-monorepo-v1.md):
-- the whole favourites schema in one file, so it moves to its service as it is.
-- It is the schema the old migrations V1..V167 built, taken from a database that ran all of them. Their
-- history and the reasons behind each column stay in Git (tag v1-modular-monolith and the step-0b merge).

CREATE SCHEMA favourites;

CREATE TABLE favourites.cars (
    listing_id uuid NOT NULL,
    car_name character varying(200),
    thumbnail_url character varying(1000),
    city character varying(200),
    daily_price_amount numeric(12,2) NOT NULL,
    daily_price_currency character varying(3) NOT NULL,
    status character varying(20) NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE favourites.cars_aud (
    rev bigint NOT NULL,
    revtype smallint,
    listing_id uuid NOT NULL,
    car_name character varying(200),
    thumbnail_url character varying(1000),
    city character varying(200),
    daily_price_amount numeric(12,2),
    daily_price_currency character varying(3),
    status character varying(20),
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE favourites.favourites (
    id uuid NOT NULL,
    renter_id uuid NOT NULL,
    listing_id uuid NOT NULL,
    status character varying(20) NOT NULL,
    saved_at timestamp(6) without time zone NOT NULL,
    removed_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE favourites.favourites_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    renter_id uuid,
    listing_id uuid,
    status character varying(20),
    saved_at timestamp(6) without time zone,
    removed_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

ALTER TABLE ONLY favourites.cars_aud
    ADD CONSTRAINT cars_aud_pkey PRIMARY KEY (rev, listing_id);

ALTER TABLE ONLY favourites.cars
    ADD CONSTRAINT cars_pkey PRIMARY KEY (listing_id);

ALTER TABLE ONLY favourites.favourites_aud
    ADD CONSTRAINT favourites_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY favourites.favourites
    ADD CONSTRAINT favourites_one_per_renter_and_car UNIQUE (renter_id, listing_id);

ALTER TABLE ONLY favourites.favourites
    ADD CONSTRAINT favourites_pkey PRIMARY KEY (id);

CREATE INDEX favourites_renter_saved_idx ON favourites.favourites USING btree (renter_id, status, saved_at DESC);

ALTER TABLE ONLY favourites.cars_aud
    ADD CONSTRAINT cars_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY favourites.favourites_aud
    ADD CONSTRAINT favourites_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);
