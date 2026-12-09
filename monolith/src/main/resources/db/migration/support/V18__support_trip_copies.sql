-- Migration step 7 (D4): Support keeps its own copy of each booked trip, filled from Booking's events, instead of
-- asking Booking's open host service booking.Trips. No backfill: the microservices branch starts from a fresh
-- database (Marko, 2026-12-09).

CREATE TABLE support.trips (
    id uuid NOT NULL,
    renter_id uuid NOT NULL,
    host_id uuid NOT NULL,
    car_name character varying(200),
    start_date date NOT NULL,
    end_date date NOT NULL,
    ended_early boolean DEFAULT false NOT NULL,
    status character varying(20) NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT trips_pkey PRIMARY KEY (id),
    CONSTRAINT trips_status_chk CHECK (status IN ('REQUESTED', 'CONFIRMED', 'IN_PROGRESS', 'COMPLETED', 'CANCELLED',
                                                  'DECLINED', 'EXPIRED'))
);

CREATE TABLE support.trips_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    renter_id uuid,
    host_id uuid,
    car_name character varying(200),
    start_date date,
    end_date date,
    ended_early boolean,
    status character varying(20),
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone,
    CONSTRAINT trips_aud_pkey PRIMARY KEY (rev, id),
    CONSTRAINT trips_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions (id)
);
