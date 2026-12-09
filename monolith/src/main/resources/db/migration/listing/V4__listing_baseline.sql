-- Module listing: its tables, their _aud history tables, indexes, constraints and triggers.
-- Baseline of the microservices branch (migration step 1, docs/architecture/migration-step-1-monorepo-v1.md):
-- the whole listing schema in one file, so it moves to its service as it is.
-- It is the schema the old migrations V1..V167 built, taken from a database that ran all of them. Their
-- history and the reasons behind each column stay in Git (tag v1-modular-monolith and the step-0b merge).

CREATE SCHEMA listing;

CREATE TABLE listing.host_images (
    id uuid NOT NULL,
    host_id uuid NOT NULL,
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

CREATE TABLE listing.host_images_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    host_id uuid,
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

CREATE TABLE listing.host_profiles (
    id uuid NOT NULL,
    first_name character varying(100) NOT NULL,
    photo_thumbnail_url character varying(1000),
    changed_at timestamp(6) without time zone NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE listing.host_profiles_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    first_name character varying(100),
    photo_thumbnail_url character varying(1000),
    changed_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE listing.hosts (
    id uuid NOT NULL,
    active boolean NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE listing.hosts_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    active boolean,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE listing.listings (
    id uuid NOT NULL,
    host_id uuid NOT NULL,
    make character varying(50),
    model character varying(50),
    production_year integer,
    plate character varying(15),
    vin character varying(17),
    body_type character varying(20),
    transmission character varying(20),
    fuel_type character varying(20),
    seats integer,
    doors integer,
    features jsonb DEFAULT '[]'::jsonb NOT NULL,
    min_age integer NOT NULL,
    min_license_years integer NOT NULL,
    daily_mileage_limit integer,
    smoking_allowed boolean NOT NULL,
    pets_allowed boolean NOT NULL,
    latitude double precision,
    longitude double precision,
    address character varying(255),
    city character varying(100),
    daily_price_amount numeric(10,2),
    daily_price_currency character varying(3),
    photo_urls jsonb DEFAULT '[]'::jsonb NOT NULL,
    status character varying(20) NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    odometer character varying(30),
    clean_title boolean,
    sharing_goals jsonb DEFAULT '[]'::jsonb NOT NULL,
    car_usage character varying(30),
    monthly_sharing_target character varying(30),
    advance_notice character varying(20),
    min_trip_days integer,
    max_trip_days integer,
    description character varying(2000),
    photos jsonb DEFAULT '[]'::jsonb NOT NULL,
    safety_standards_version character varying(20),
    safety_standards_acknowledged_on date,
    completed_steps jsonb DEFAULT '[]'::jsonb NOT NULL,
    booking_mode character varying(20),
    pickup_instructions character varying(500),
    delivery_radius_km integer,
    delivery_base_fee_amount numeric(10,2),
    delivery_base_fee_currency character varying(3),
    delivery_fee_per_km_amount numeric(10,2),
    delivery_fee_per_km_currency character varying(3),
    delivery_free_from_days integer,
    airport_deliveries jsonb,
    delivery_airport_codes character varying(100),
    removal_reason character varying(30),
    removal_statement character varying(2000),
    removal_by uuid,
    removal_at timestamp(6) without time zone,
    removal_status_before character varying(20),
    security_deposit_amount numeric(10,2),
    security_deposit_currency character varying(3),
    CONSTRAINT listings_daily_price_amount_check CHECK ((daily_price_amount > (0)::numeric))
);

COMMENT ON COLUMN listing.listings.photo_urls IS 'No longer used: listings show only Media photos (column photos). Kept so that old rows are not lost.';

CREATE TABLE listing.listings_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    host_id uuid,
    make character varying(50),
    model character varying(50),
    production_year integer,
    plate character varying(15),
    vin character varying(17),
    body_type character varying(20),
    transmission character varying(20),
    fuel_type character varying(20),
    seats integer,
    doors integer,
    features jsonb,
    min_age integer,
    min_license_years integer,
    daily_mileage_limit integer,
    smoking_allowed boolean,
    pets_allowed boolean,
    latitude double precision,
    longitude double precision,
    address character varying(255),
    city character varying(100),
    daily_price_amount numeric(10,2),
    daily_price_currency character varying(3),
    photo_urls jsonb,
    status character varying(20),
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone,
    odometer character varying(30),
    clean_title boolean,
    sharing_goals jsonb,
    car_usage character varying(30),
    monthly_sharing_target character varying(30),
    advance_notice character varying(20),
    min_trip_days integer,
    max_trip_days integer,
    description character varying(2000),
    photos jsonb,
    safety_standards_version character varying(20),
    safety_standards_acknowledged_on date,
    completed_steps jsonb,
    booking_mode character varying(20),
    pickup_instructions character varying(500),
    delivery_radius_km integer,
    delivery_base_fee_amount numeric(10,2),
    delivery_base_fee_currency character varying(3),
    delivery_fee_per_km_amount numeric(10,2),
    delivery_fee_per_km_currency character varying(3),
    delivery_free_from_days integer,
    airport_deliveries jsonb,
    delivery_airport_codes character varying(100),
    removal_reason character varying(30),
    removal_statement character varying(2000),
    removal_by uuid,
    removal_at timestamp(6) without time zone,
    removal_status_before character varying(20),
    security_deposit_amount numeric(10,2),
    security_deposit_currency character varying(3)
);

COMMENT ON COLUMN listing.listings_aud.photo_urls IS 'No longer used (see listing.listings.photo_urls).';

ALTER TABLE ONLY listing.host_images_aud
    ADD CONSTRAINT host_images_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY listing.host_images
    ADD CONSTRAINT host_images_pkey PRIMARY KEY (id);

ALTER TABLE ONLY listing.host_profiles_aud
    ADD CONSTRAINT host_profiles_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY listing.host_profiles
    ADD CONSTRAINT host_profiles_pkey PRIMARY KEY (id);

ALTER TABLE ONLY listing.hosts_aud
    ADD CONSTRAINT hosts_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY listing.hosts
    ADD CONSTRAINT hosts_pkey PRIMARY KEY (id);

ALTER TABLE ONLY listing.listings_aud
    ADD CONSTRAINT listings_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY listing.listings
    ADD CONSTRAINT listings_pkey PRIMARY KEY (id);

CREATE INDEX host_images_host_id_idx ON listing.host_images USING btree (host_id);

CREATE INDEX idx_listings_delivery_airport_codes ON listing.listings USING btree (delivery_airport_codes) WHERE (delivery_airport_codes IS NOT NULL);

CREATE INDEX listings_active_city_idx ON listing.listings USING btree (lower(TRIM(BOTH FROM city))) WHERE (((status)::text = 'ACTIVE'::text) AND (deleted = false));

CREATE INDEX listings_host_id_idx ON listing.listings USING btree (host_id);

CREATE INDEX listings_host_status_idx ON listing.listings USING btree (host_id, status);

CREATE INDEX listings_search_idx ON listing.listings USING btree (status, latitude, longitude);

ALTER TABLE ONLY listing.host_images_aud
    ADD CONSTRAINT host_images_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY listing.host_profiles_aud
    ADD CONSTRAINT host_profiles_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY listing.hosts_aud
    ADD CONSTRAINT hosts_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY listing.listings_aud
    ADD CONSTRAINT listings_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);
