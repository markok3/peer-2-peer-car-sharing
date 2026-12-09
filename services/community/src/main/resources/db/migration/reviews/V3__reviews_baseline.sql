-- Module reviews: its tables, their _aud history tables, indexes, constraints and triggers.
-- Baseline of the microservices branch (migration step 1, docs/architecture/migration-step-1-monorepo-v1.md):
-- the whole reviews schema in one file, so it moves to its service as it is.
-- It is the schema the old migrations V1..V167 built, taken from a database that ran all of them. Their
-- history and the reasons behind each column stay in Git (tag v1-modular-monolith and the step-0b merge).

CREATE SCHEMA reviews;

CREATE TABLE reviews.reviewer_names (
    id uuid NOT NULL,
    party character varying(20) NOT NULL,
    account_id uuid NOT NULL,
    first_name character varying(100),
    last_name character varying(100),
    changed_at timestamp(6) without time zone NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE reviews.reviewer_names_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    party character varying(20),
    account_id uuid,
    first_name character varying(100),
    last_name character varying(100),
    changed_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE reviews.trip_reviews (
    booking_id uuid NOT NULL,
    listing_id uuid NOT NULL,
    renter_id uuid NOT NULL,
    host_id uuid NOT NULL,
    car_name character varying(200),
    renter_name character varying(200) NOT NULL,
    host_name character varying(200) NOT NULL,
    trip_ended_on date NOT NULL,
    status character varying(20) NOT NULL,
    closes_at timestamp(6) without time zone NOT NULL,
    published_at timestamp(6) without time zone,
    car_review_rating integer,
    car_review_cleanliness integer,
    car_review_maintenance integer,
    car_review_communication integer,
    car_review_convenience integer,
    car_review_accuracy integer,
    car_review_comment character varying(1000),
    car_review_written_at timestamp(6) without time zone,
    renter_review_rating integer,
    renter_review_communication integer,
    renter_review_cleanliness integer,
    renter_review_rules_followed integer,
    renter_review_comment character varying(1000),
    renter_review_written_at timestamp(6) without time zone,
    host_reply_text character varying(1000),
    host_reply_replied_at timestamp(6) without time zone,
    car_review_removal_reason character varying(40),
    car_review_removal_note character varying(500),
    car_review_removed_at timestamp(6) without time zone,
    renter_review_removal_reason character varying(40),
    renter_review_removal_note character varying(500),
    renter_review_removed_at timestamp(6) without time zone,
    car_review_shown boolean DEFAULT false NOT NULL,
    renter_review_shown boolean DEFAULT false NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT trip_reviews_car_stars_check CHECK (((car_review_rating >= 1) AND (car_review_rating <= 5))),
    CONSTRAINT trip_reviews_renter_stars_check CHECK (((renter_review_rating >= 1) AND (renter_review_rating <= 5))),
    CONSTRAINT trip_reviews_status_check CHECK (((status)::text = ANY ((ARRAY['OPEN'::character varying, 'PUBLISHED'::character varying, 'CLOSED'::character varying])::text[])))
);

CREATE TABLE reviews.trip_reviews_aud (
    rev bigint NOT NULL,
    revtype smallint,
    booking_id uuid NOT NULL,
    listing_id uuid,
    renter_id uuid,
    host_id uuid,
    car_name character varying(200),
    renter_name character varying(200),
    host_name character varying(200),
    trip_ended_on date,
    status character varying(20),
    closes_at timestamp(6) without time zone,
    published_at timestamp(6) without time zone,
    car_review_rating integer,
    car_review_cleanliness integer,
    car_review_maintenance integer,
    car_review_communication integer,
    car_review_convenience integer,
    car_review_accuracy integer,
    car_review_comment character varying(1000),
    car_review_written_at timestamp(6) without time zone,
    renter_review_rating integer,
    renter_review_communication integer,
    renter_review_cleanliness integer,
    renter_review_rules_followed integer,
    renter_review_comment character varying(1000),
    renter_review_written_at timestamp(6) without time zone,
    host_reply_text character varying(1000),
    host_reply_replied_at timestamp(6) without time zone,
    car_review_removal_reason character varying(40),
    car_review_removal_note character varying(500),
    car_review_removed_at timestamp(6) without time zone,
    renter_review_removal_reason character varying(40),
    renter_review_removal_note character varying(500),
    renter_review_removed_at timestamp(6) without time zone,
    car_review_shown boolean,
    renter_review_shown boolean,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

ALTER TABLE ONLY reviews.reviewer_names_aud
    ADD CONSTRAINT reviewer_names_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY reviews.reviewer_names
    ADD CONSTRAINT reviewer_names_pkey PRIMARY KEY (id);

ALTER TABLE ONLY reviews.trip_reviews_aud
    ADD CONSTRAINT trip_reviews_aud_pkey PRIMARY KEY (rev, booking_id);

ALTER TABLE ONLY reviews.trip_reviews
    ADD CONSTRAINT trip_reviews_pkey PRIMARY KEY (booking_id);

CREATE INDEX trip_reviews_host_shown_idx ON reviews.trip_reviews USING btree (host_id, published_at DESC) WHERE car_review_shown;

CREATE INDEX trip_reviews_host_status_idx ON reviews.trip_reviews USING btree (host_id, status);

CREATE INDEX trip_reviews_listing_shown_idx ON reviews.trip_reviews USING btree (listing_id, published_at DESC) WHERE car_review_shown;

CREATE INDEX trip_reviews_open_idx ON reviews.trip_reviews USING btree (closes_at) WHERE ((status)::text = 'OPEN'::text);

CREATE INDEX trip_reviews_renter_shown_idx ON reviews.trip_reviews USING btree (renter_id, published_at DESC) WHERE renter_review_shown;

CREATE INDEX trip_reviews_renter_status_idx ON reviews.trip_reviews USING btree (renter_id, status);

ALTER TABLE ONLY reviews.reviewer_names_aud
    ADD CONSTRAINT reviewer_names_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY reviews.trip_reviews_aud
    ADD CONSTRAINT trip_reviews_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);
