-- Module media: its tables, their _aud history tables, indexes, constraints and triggers.
-- Baseline of the microservices branch (migration step 1, docs/architecture/migration-step-1-monorepo-v1.md):
-- the whole media schema in one file, so it moves to its service as it is.
-- It is the schema the old migrations V1..V167 built, taken from a database that ran all of them. Their
-- history and the reasons behind each column stay in Git (tag v1-modular-monolith and the step-0b merge).

CREATE SCHEMA media;

CREATE TABLE media.images (
    id uuid NOT NULL,
    uploader_kind character varying(10) NOT NULL,
    uploader_id uuid NOT NULL,
    access character varying(10) NOT NULL,
    status character varying(20) NOT NULL,
    declared_format character varying(10) NOT NULL,
    declared_size_bytes bigint NOT NULL,
    upload_key character varying(200) NOT NULL,
    detected_format character varying(10),
    width integer,
    height integer,
    master_key character varying(200),
    variants jsonb DEFAULT '[]'::jsonb NOT NULL,
    spec_version integer DEFAULT 0 NOT NULL,
    rejection_reason character varying(500),
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    CONSTRAINT images_declared_size_bytes_check CHECK ((declared_size_bytes > 0))
);

CREATE TABLE media.images_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    uploader_kind character varying(10),
    uploader_id uuid,
    access character varying(10),
    status character varying(20),
    declared_format character varying(10),
    declared_size_bytes bigint,
    upload_key character varying(200),
    detected_format character varying(10),
    width integer,
    height integer,
    master_key character varying(200),
    variants jsonb,
    spec_version integer,
    rejection_reason character varying(500),
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

ALTER TABLE ONLY media.images_aud
    ADD CONSTRAINT images_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY media.images
    ADD CONSTRAINT images_pkey PRIMARY KEY (id);

CREATE INDEX images_status_spec_idx ON media.images USING btree (status, spec_version);

CREATE INDEX images_uploader_idx ON media.images USING btree (uploader_kind, uploader_id);

ALTER TABLE ONLY media.images_aud
    ADD CONSTRAINT images_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);
