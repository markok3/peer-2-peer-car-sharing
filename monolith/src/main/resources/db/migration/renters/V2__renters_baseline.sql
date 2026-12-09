-- Module renters: its tables, their _aud history tables, indexes, constraints and triggers.
-- Baseline of the microservices branch (migration step 1, docs/architecture/migration-step-1-monorepo-v1.md):
-- the whole renters schema in one file, so it moves to its service as it is.
-- It is the schema the old migrations V1..V167 built, taken from a database that ran all of them. Their
-- history and the reasons behind each column stay in Git (tag v1-modular-monolith and the step-0b merge).

CREATE SCHEMA renters;

CREATE TABLE renters.renter_accounts (
    id uuid NOT NULL,
    first_name character varying(100) NOT NULL,
    last_name character varying(100) NOT NULL,
    email character varying(254) NOT NULL,
    license_number character varying(50),
    license_issued_on date,
    license_expires_on date,
    license_verified boolean,
    status character varying(20) NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    license_check_id character varying(100),
    license_check_status character varying(20),
    license_check_retry_hint character varying(500),
    license_check_started_at timestamp(6) without time zone,
    license_check_decided_at timestamp(6) without time zone,
    email_trip_updates boolean DEFAULT true NOT NULL,
    email_tips_and_offers boolean DEFAULT false NOT NULL,
    pending_email character varying(254),
    pending_email_token_hash character varying(64),
    pending_email_expires_at timestamp(6) without time zone,
    restriction_kind character varying(20),
    restriction_reason character varying(30),
    restriction_statement character varying(2000),
    restriction_decided_by uuid,
    restriction_decided_at timestamp(6) without time zone,
    restriction_appeal_until timestamp(6) without time zone
);

CREATE TABLE renters.renter_accounts_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    first_name character varying(100),
    last_name character varying(100),
    email character varying(254),
    license_number character varying(50),
    license_issued_on date,
    license_expires_on date,
    license_verified boolean,
    status character varying(20),
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone,
    license_check_id character varying(100),
    license_check_status character varying(20),
    license_check_retry_hint character varying(500),
    license_check_started_at timestamp(6) without time zone,
    license_check_decided_at timestamp(6) without time zone,
    email_trip_updates boolean,
    email_tips_and_offers boolean,
    pending_email character varying(254),
    pending_email_token_hash character varying(64),
    pending_email_expires_at timestamp(6) without time zone,
    restriction_kind character varying(20),
    restriction_reason character varying(30),
    restriction_statement character varying(2000),
    restriction_decided_by uuid,
    restriction_decided_at timestamp(6) without time zone,
    restriction_appeal_until timestamp(6) without time zone
);

ALTER TABLE ONLY renters.renter_accounts_aud
    ADD CONSTRAINT renter_accounts_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY renters.renter_accounts
    ADD CONSTRAINT renter_accounts_pkey PRIMARY KEY (id);

CREATE INDEX renter_accounts_email_lower_idx ON renters.renter_accounts USING btree (lower((email)::text));

ALTER TABLE ONLY renters.renter_accounts_aud
    ADD CONSTRAINT renter_accounts_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);
