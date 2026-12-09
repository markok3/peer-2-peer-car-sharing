-- Module claims: its tables, their _aud history tables, indexes, constraints and triggers.
-- Baseline of the microservices branch (migration step 1, docs/architecture/migration-step-1-monorepo-v1.md):
-- the whole claims schema in one file, so it moves to its service as it is.
-- It is the schema the old migrations V1..V167 built, taken from a database that ran all of them. Their
-- history and the reasons behind each column stay in Git (tag v1-modular-monolith and the step-0b merge).

CREATE SCHEMA claims;

CREATE TABLE claims.claim_entries (
    id uuid NOT NULL,
    claim_id uuid NOT NULL,
    sequence integer NOT NULL,
    author character varying(20) NOT NULL,
    author_id uuid,
    author_name character varying(200),
    kind character varying(20) NOT NULL,
    text character varying(2000),
    internal boolean NOT NULL,
    posted_at timestamp(6) without time zone NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE claims.claim_entries_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    claim_id uuid,
    sequence integer,
    author character varying(20),
    author_id uuid,
    author_name character varying(200),
    kind character varying(20),
    text character varying(2000),
    internal boolean,
    posted_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE claims.claim_photos (
    id uuid NOT NULL,
    uploader_kind character varying(10) NOT NULL,
    uploader_id uuid NOT NULL,
    status character varying(20) NOT NULL,
    spec_version integer NOT NULL,
    thumbnail_url character varying(1000),
    small_url character varying(1000),
    medium_url character varying(1000),
    large_url character varying(1000),
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE claims.claim_photos_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    uploader_kind character varying(10),
    uploader_id uuid,
    status character varying(20),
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

CREATE TABLE claims.damage_claims (
    id uuid NOT NULL,
    booking_id uuid NOT NULL,
    listing_id uuid NOT NULL,
    host_id uuid NOT NULL,
    renter_id uuid NOT NULL,
    car_name character varying(200),
    host_name character varying(200) NOT NULL,
    renter_name character varying(200) NOT NULL,
    trip_start_date date NOT NULL,
    trip_end_date date NOT NULL,
    status character varying(20) NOT NULL,
    items jsonb NOT NULL,
    damages jsonb NOT NULL,
    claimed_amount numeric(12,2) NOT NULL,
    claimed_currency character varying(3) NOT NULL,
    filed_at timestamp(6) without time zone NOT NULL,
    answer_due_at timestamp(6) without time zone NOT NULL,
    answer character varying(20),
    answer_comment character varying(2000),
    answered_at timestamp(6) without time zone,
    in_review_since timestamp(6) without time zone,
    decision_outcome character varying(20),
    decision_approved_amount numeric(12,2),
    decision_approved_currency character varying(3),
    decision_reason character varying(40),
    decision_note character varying(2000),
    decision_decided_by uuid,
    decision_decided_by_name character varying(200),
    decision_decided_at timestamp(6) without time zone,
    withdrawn_at timestamp(6) without time zone,
    last_activity_at timestamp(6) without time zone NOT NULL,
    entry_count integer DEFAULT 0 NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE claims.damage_claims_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    booking_id uuid,
    listing_id uuid,
    host_id uuid,
    renter_id uuid,
    car_name character varying(200),
    host_name character varying(200),
    renter_name character varying(200),
    trip_start_date date,
    trip_end_date date,
    status character varying(20),
    items jsonb,
    damages jsonb,
    claimed_amount numeric(12,2),
    claimed_currency character varying(3),
    filed_at timestamp(6) without time zone,
    answer_due_at timestamp(6) without time zone,
    answer character varying(20),
    answer_comment character varying(2000),
    answered_at timestamp(6) without time zone,
    in_review_since timestamp(6) without time zone,
    decision_outcome character varying(20),
    decision_approved_amount numeric(12,2),
    decision_approved_currency character varying(3),
    decision_reason character varying(40),
    decision_note character varying(2000),
    decision_decided_by uuid,
    decision_decided_by_name character varying(200),
    decision_decided_at timestamp(6) without time zone,
    withdrawn_at timestamp(6) without time zone,
    last_activity_at timestamp(6) without time zone,
    entry_count integer,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE claims.party_names (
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

CREATE TABLE claims.party_names_aud (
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

ALTER TABLE ONLY claims.claim_entries_aud
    ADD CONSTRAINT claim_entries_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY claims.claim_entries
    ADD CONSTRAINT claim_entries_pkey PRIMARY KEY (id);

ALTER TABLE ONLY claims.claim_photos_aud
    ADD CONSTRAINT claim_photos_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY claims.claim_photos
    ADD CONSTRAINT claim_photos_pkey PRIMARY KEY (id);

ALTER TABLE ONLY claims.damage_claims_aud
    ADD CONSTRAINT damage_claims_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY claims.damage_claims
    ADD CONSTRAINT damage_claims_pkey PRIMARY KEY (id);

ALTER TABLE ONLY claims.party_names_aud
    ADD CONSTRAINT party_names_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY claims.party_names
    ADD CONSTRAINT party_names_pkey PRIMARY KEY (id);

CREATE UNIQUE INDEX claim_entries_sequence_uq ON claims.claim_entries USING btree (claim_id, sequence);

CREATE UNIQUE INDEX damage_claims_booking_uq ON claims.damage_claims USING btree (booking_id);

CREATE INDEX damage_claims_host_idx ON claims.damage_claims USING btree (host_id, filed_at DESC);

CREATE INDEX damage_claims_listing_idx ON claims.damage_claims USING btree (listing_id, filed_at DESC);

CREATE INDEX damage_claims_renter_idx ON claims.damage_claims USING btree (renter_id, filed_at DESC);

CREATE INDEX damage_claims_status_idx ON claims.damage_claims USING btree (status, answer_due_at);

ALTER TABLE ONLY claims.claim_entries_aud
    ADD CONSTRAINT claim_entries_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY claims.claim_entries
    ADD CONSTRAINT claim_entries_claim_id_fkey FOREIGN KEY (claim_id) REFERENCES claims.damage_claims(id);

ALTER TABLE ONLY claims.claim_photos_aud
    ADD CONSTRAINT claim_photos_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY claims.damage_claims_aud
    ADD CONSTRAINT damage_claims_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY claims.party_names_aud
    ADD CONSTRAINT party_names_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);
