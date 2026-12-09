-- Module hosts: its tables, their _aud history tables, indexes, constraints and triggers.
-- Baseline of the microservices branch (migration step 1, docs/architecture/migration-step-1-monorepo-v1.md):
-- the whole hosts schema in one file, so it moves to its service as it is.
-- It is the schema the old migrations V1..V167 built, taken from a database that ran all of them. Their
-- history and the reasons behind each column stay in Git (tag v1-modular-monolith and the step-0b merge).

CREATE SCHEMA hosts;

CREATE TABLE hosts.host_accounts (
    id uuid NOT NULL,
    first_name character varying(100) NOT NULL,
    last_name character varying(100) NOT NULL,
    email character varying(254) NOT NULL,
    status character varying(20) NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    payout_iban character varying(34),
    payout_account_holder character varying(200),
    agreement_version character varying(20),
    agreement_accepted_on date,
    profile_photo_id uuid,
    profile_photo_spec_version integer,
    profile_photo_thumbnail_url character varying(1000),
    profile_photo_small_url character varying(1000),
    profile_photo_medium_url character varying(1000),
    profile_photo_large_url character varying(1000),
    phone_number character varying(16),
    license_country character varying(2),
    license_number character varying(30),
    license_first_name character varying(100),
    license_last_name character varying(100),
    license_date_of_birth date,
    license_expires_on date,
    email_trip_updates boolean DEFAULT true NOT NULL,
    email_tips_and_offers boolean DEFAULT false NOT NULL,
    pending_email character varying(254),
    pending_email_token_hash character varying(64),
    pending_email_expires_at timestamp(6) without time zone,
    sms_trip_updates boolean DEFAULT true NOT NULL,
    public_profile_shared_at timestamp(6) without time zone,
    restriction_kind character varying(20),
    restriction_reason character varying(30),
    restriction_statement character varying(2000),
    restriction_decided_by uuid,
    restriction_decided_at timestamp(6) without time zone,
    restriction_appeal_until timestamp(6) without time zone,
    status_before_restriction character varying(20)
);

COMMENT ON COLUMN hosts.host_accounts.license_country IS 'Unused since V18: hosts have no driver''s license';

COMMENT ON COLUMN hosts.host_accounts.license_number IS 'Unused since V18: hosts have no driver''s license';

COMMENT ON COLUMN hosts.host_accounts.license_first_name IS 'Unused since V18: hosts have no driver''s license';

COMMENT ON COLUMN hosts.host_accounts.license_last_name IS 'Unused since V18: hosts have no driver''s license';

COMMENT ON COLUMN hosts.host_accounts.license_date_of_birth IS 'Unused since V18: hosts have no driver''s license';

COMMENT ON COLUMN hosts.host_accounts.license_expires_on IS 'Unused since V18: hosts have no driver''s license';

CREATE TABLE hosts.host_accounts_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    first_name character varying(100),
    last_name character varying(100),
    email character varying(254),
    status character varying(20),
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone,
    payout_iban character varying(34),
    payout_account_holder character varying(200),
    agreement_version character varying(20),
    agreement_accepted_on date,
    profile_photo_id uuid,
    profile_photo_spec_version integer,
    profile_photo_thumbnail_url character varying(1000),
    profile_photo_small_url character varying(1000),
    profile_photo_medium_url character varying(1000),
    profile_photo_large_url character varying(1000),
    phone_number character varying(16),
    license_country character varying(2),
    license_number character varying(30),
    license_first_name character varying(100),
    license_last_name character varying(100),
    license_date_of_birth date,
    license_expires_on date,
    email_trip_updates boolean,
    email_tips_and_offers boolean,
    pending_email character varying(254),
    pending_email_token_hash character varying(64),
    pending_email_expires_at timestamp(6) without time zone,
    sms_trip_updates boolean,
    public_profile_shared_at timestamp(6) without time zone,
    restriction_kind character varying(20),
    restriction_reason character varying(30),
    restriction_statement character varying(2000),
    restriction_decided_by uuid,
    restriction_decided_at timestamp(6) without time zone,
    restriction_appeal_until timestamp(6) without time zone,
    status_before_restriction character varying(20)
);

CREATE TABLE hosts.uploaded_images (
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

CREATE TABLE hosts.uploaded_images_aud (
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

ALTER TABLE ONLY hosts.host_accounts_aud
    ADD CONSTRAINT host_accounts_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY hosts.host_accounts
    ADD CONSTRAINT host_accounts_pkey PRIMARY KEY (id);

ALTER TABLE ONLY hosts.uploaded_images_aud
    ADD CONSTRAINT uploaded_images_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY hosts.uploaded_images
    ADD CONSTRAINT uploaded_images_pkey PRIMARY KEY (id);

CREATE INDEX host_accounts_email_lower_idx ON hosts.host_accounts USING btree (lower((email)::text));

CREATE INDEX uploaded_images_host_id_idx ON hosts.uploaded_images USING btree (host_id);

ALTER TABLE ONLY hosts.host_accounts_aud
    ADD CONSTRAINT host_accounts_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY hosts.uploaded_images_aud
    ADD CONSTRAINT uploaded_images_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);
