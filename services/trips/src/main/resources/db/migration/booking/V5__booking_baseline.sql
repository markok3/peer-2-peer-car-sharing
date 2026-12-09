-- Module booking: its tables, their _aud history tables, indexes, constraints and triggers.
-- Baseline of the microservices branch (migration step 1, docs/architecture/migration-step-1-monorepo-v1.md):
-- the whole booking schema in one file, so it moves to its service as it is.
-- It is the schema the old migrations V1..V167 built, taken from a database that ran all of them. Their
-- history and the reasons behind each column stay in Git (tag v1-modular-monolith and the step-0b merge).

CREATE SCHEMA booking;

CREATE TABLE booking.bookings (
    id uuid NOT NULL,
    listing_id uuid NOT NULL,
    renter_id uuid NOT NULL,
    host_id uuid NOT NULL,
    start_date date NOT NULL,
    end_date date NOT NULL,
    total_price_amount numeric(12,2) NOT NULL,
    total_price_currency character varying(3) NOT NULL,
    status character varying(20) NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    booking_mode character varying(20),
    placed_at timestamp(6) without time zone,
    car_name character varying(200),
    car_thumbnail_url character varying(1000),
    car_city character varying(100),
    car_pickup_address character varying(300),
    renter_first_name character varying(100),
    daily_price_amount numeric(10,2),
    daily_price_currency character varying(3),
    response_deadline timestamp(6) without time zone,
    decline_reason character varying(20),
    decline_message character varying(500),
    cancelled_by character varying(10),
    cancelled_at timestamp(6) without time zone,
    cancel_reason character varying(30),
    cancel_message character varying(500),
    payment_authorization_id uuid,
    pick_up_reminded_at timestamp(6) without time zone,
    return_reminded_at timestamp(6) without time zone,
    answered_at timestamp(6) without time zone,
    early_return_date date,
    early_return_booked_end_date date,
    early_return_status character varying(20),
    early_return_requested_at timestamp(6) without time zone,
    early_return_renter_message character varying(500),
    early_return_answered_at timestamp(6) without time zone,
    early_return_host_message character varying(500),
    early_return_refund_amount numeric(12,2),
    early_return_refund_currency character varying(3),
    car_pickup_latitude double precision,
    car_pickup_longitude double precision,
    car_pickup_instructions character varying(500),
    delivery_airport_code character varying(3),
    delivery_address character varying(300),
    delivery_latitude double precision,
    delivery_longitude double precision,
    delivery_distance_km integer,
    delivery_fee_amount numeric(10,2),
    delivery_fee_currency character varying(3),
    delivery_handover character varying(30),
    delivery_instructions character varying(500),
    security_deposit_amount numeric(10,2),
    security_deposit_currency character varying(3),
    CONSTRAINT bookings_check CHECK ((end_date > start_date)),
    CONSTRAINT bookings_early_return_refund_chk CHECK (((early_return_refund_amount IS NULL) OR (early_return_refund_amount >= (0)::numeric))),
    CONSTRAINT bookings_early_return_status_chk CHECK (((early_return_status IS NULL) OR ((early_return_status)::text = ANY ((ARRAY['REQUESTED'::character varying, 'ACCEPTED'::character varying, 'DECLINED'::character varying, 'WITHDRAWN'::character varying, 'LAPSED'::character varying, 'RETURNED'::character varying, 'MISSED'::character varying])::text[]))))
);

CREATE TABLE booking.bookings_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    listing_id uuid,
    renter_id uuid,
    host_id uuid,
    start_date date,
    end_date date,
    total_price_amount numeric(12,2),
    total_price_currency character varying(3),
    status character varying(20),
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone,
    booking_mode character varying(20),
    placed_at timestamp(6) without time zone,
    car_name character varying(200),
    car_thumbnail_url character varying(1000),
    car_city character varying(100),
    car_pickup_address character varying(300),
    renter_first_name character varying(100),
    daily_price_amount numeric(10,2),
    daily_price_currency character varying(3),
    response_deadline timestamp(6) without time zone,
    decline_reason character varying(20),
    decline_message character varying(500),
    cancelled_by character varying(10),
    cancelled_at timestamp(6) without time zone,
    cancel_reason character varying(30),
    cancel_message character varying(500),
    payment_authorization_id uuid,
    pick_up_reminded_at timestamp(6) without time zone,
    return_reminded_at timestamp(6) without time zone,
    answered_at timestamp(6) without time zone,
    early_return_date date,
    early_return_booked_end_date date,
    early_return_status character varying(20),
    early_return_requested_at timestamp(6) without time zone,
    early_return_renter_message character varying(500),
    early_return_answered_at timestamp(6) without time zone,
    early_return_host_message character varying(500),
    early_return_refund_amount numeric(12,2),
    early_return_refund_currency character varying(3),
    car_pickup_latitude double precision,
    car_pickup_longitude double precision,
    car_pickup_instructions character varying(500),
    delivery_airport_code character varying(3),
    delivery_address character varying(300),
    delivery_latitude double precision,
    delivery_longitude double precision,
    delivery_distance_km integer,
    delivery_fee_amount numeric(10,2),
    delivery_fee_currency character varying(3),
    delivery_handover character varying(30),
    delivery_instructions character varying(500),
    security_deposit_amount numeric(10,2),
    security_deposit_currency character varying(3)
);

CREATE TABLE booking.calendar_blocks (
    id uuid NOT NULL,
    listing_id uuid NOT NULL,
    start_date date NOT NULL,
    end_date date NOT NULL,
    note character varying(200),
    active boolean NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT calendar_blocks_check CHECK ((end_date > start_date))
);

CREATE TABLE booking.calendar_blocks_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    listing_id uuid,
    start_date date,
    end_date date,
    note character varying(200),
    active boolean,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE booking.calendar_reservations (
    booking_id uuid NOT NULL,
    listing_id uuid NOT NULL,
    start_date date NOT NULL,
    end_date date NOT NULL,
    active boolean NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT calendar_reservations_check CHECK ((end_date > start_date))
);

CREATE TABLE booking.calendar_reservations_aud (
    rev bigint NOT NULL,
    revtype smallint,
    booking_id uuid NOT NULL,
    listing_id uuid,
    start_date date,
    end_date date,
    active boolean,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE booking.car_calendars (
    listing_id uuid NOT NULL,
    host_id uuid NOT NULL,
    daily_price_amount numeric(10,2) NOT NULL,
    daily_price_currency character varying(3) NOT NULL,
    bookable boolean NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    booking_mode character varying(20),
    advance_notice_hours bigint,
    min_trip_days integer,
    max_trip_days integer,
    car_name character varying(200),
    thumbnail_url character varying(1000),
    city character varying(100),
    pickup_address character varying(300),
    pickup_latitude double precision,
    pickup_longitude double precision,
    pickup_instructions character varying(500),
    delivery_radius_km integer,
    delivery_base_fee_amount numeric(10,2),
    delivery_base_fee_currency character varying(3),
    delivery_fee_per_km_amount numeric(10,2),
    delivery_fee_per_km_currency character varying(3),
    delivery_free_from_days integer,
    airport_deliveries jsonb,
    security_deposit_amount numeric(10,2),
    security_deposit_currency character varying(3)
);

CREATE TABLE booking.car_calendars_aud (
    rev bigint NOT NULL,
    revtype smallint,
    listing_id uuid NOT NULL,
    host_id uuid,
    daily_price_amount numeric(10,2),
    daily_price_currency character varying(3),
    bookable boolean,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone,
    booking_mode character varying(20),
    advance_notice_hours bigint,
    min_trip_days integer,
    max_trip_days integer,
    car_name character varying(200),
    thumbnail_url character varying(1000),
    city character varying(100),
    pickup_address character varying(300),
    pickup_latitude double precision,
    pickup_longitude double precision,
    pickup_instructions character varying(500),
    delivery_radius_km integer,
    delivery_base_fee_amount numeric(10,2),
    delivery_base_fee_currency character varying(3),
    delivery_fee_per_km_amount numeric(10,2),
    delivery_fee_per_km_currency character varying(3),
    delivery_free_from_days integer,
    airport_deliveries jsonb,
    security_deposit_amount numeric(10,2),
    security_deposit_currency character varying(3)
);

CREATE TABLE booking.renters (
    id uuid NOT NULL,
    license_valid_until date,
    active boolean NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE booking.renters_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    license_valid_until date,
    active boolean,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE booking.trip_hosts (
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

CREATE TABLE booking.trip_hosts_aud (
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

ALTER TABLE ONLY booking.bookings_aud
    ADD CONSTRAINT bookings_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY booking.bookings
    ADD CONSTRAINT bookings_pkey PRIMARY KEY (id);

ALTER TABLE ONLY booking.calendar_blocks_aud
    ADD CONSTRAINT calendar_blocks_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY booking.calendar_blocks
    ADD CONSTRAINT calendar_blocks_pkey PRIMARY KEY (id);

ALTER TABLE ONLY booking.calendar_reservations_aud
    ADD CONSTRAINT calendar_reservations_aud_pkey PRIMARY KEY (rev, booking_id);

ALTER TABLE ONLY booking.calendar_reservations
    ADD CONSTRAINT calendar_reservations_pkey PRIMARY KEY (booking_id);

ALTER TABLE ONLY booking.car_calendars_aud
    ADD CONSTRAINT car_calendars_aud_pkey PRIMARY KEY (rev, listing_id);

ALTER TABLE ONLY booking.car_calendars
    ADD CONSTRAINT car_calendars_pkey PRIMARY KEY (listing_id);

ALTER TABLE ONLY booking.renters_aud
    ADD CONSTRAINT renters_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY booking.renters
    ADD CONSTRAINT renters_pkey PRIMARY KEY (id);

ALTER TABLE ONLY booking.trip_hosts_aud
    ADD CONSTRAINT trip_hosts_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY booking.trip_hosts
    ADD CONSTRAINT trip_hosts_pkey PRIMARY KEY (id);

CREATE INDEX bookings_host_idx ON booking.bookings USING btree (host_id);

CREATE INDEX bookings_listing_idx ON booking.bookings USING btree (listing_id);

CREATE INDEX bookings_listing_status_idx ON booking.bookings USING btree (listing_id, status);

CREATE UNIQUE INDEX bookings_payment_authorization_uq ON booking.bookings USING btree (payment_authorization_id) WHERE (payment_authorization_id IS NOT NULL);

CREATE INDEX bookings_pick_up_reminder_idx ON booking.bookings USING btree (status, start_date) WHERE (pick_up_reminded_at IS NULL);

CREATE INDEX bookings_renter_idx ON booking.bookings USING btree (renter_id);

CREATE INDEX bookings_request_deadline_idx ON booking.bookings USING btree (status, response_deadline);

CREATE INDEX bookings_return_reminder_idx ON booking.bookings USING btree (status, end_date) WHERE (return_reminded_at IS NULL);

CREATE INDEX calendar_blocks_listing_end_idx ON booking.calendar_blocks USING btree (listing_id, end_date);

CREATE INDEX calendar_blocks_listing_idx ON booking.calendar_blocks USING btree (listing_id, start_date);

CREATE INDEX calendar_reservations_listing_end_idx ON booking.calendar_reservations USING btree (listing_id, end_date);

CREATE INDEX calendar_reservations_listing_idx ON booking.calendar_reservations USING btree (listing_id, start_date);

ALTER TABLE ONLY booking.bookings_aud
    ADD CONSTRAINT bookings_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY booking.calendar_blocks_aud
    ADD CONSTRAINT calendar_blocks_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY booking.calendar_blocks
    ADD CONSTRAINT calendar_blocks_listing_id_fkey FOREIGN KEY (listing_id) REFERENCES booking.car_calendars(listing_id);

ALTER TABLE ONLY booking.calendar_reservations_aud
    ADD CONSTRAINT calendar_reservations_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY booking.calendar_reservations
    ADD CONSTRAINT calendar_reservations_listing_id_fkey FOREIGN KEY (listing_id) REFERENCES booking.car_calendars(listing_id);

ALTER TABLE ONLY booking.car_calendars_aud
    ADD CONSTRAINT car_calendars_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY booking.renters_aud
    ADD CONSTRAINT renters_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY booking.trip_hosts_aud
    ADD CONSTRAINT trip_hosts_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);
