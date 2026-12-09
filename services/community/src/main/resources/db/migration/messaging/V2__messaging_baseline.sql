-- Module messaging: its tables, their _aud history tables, indexes, constraints and triggers.
-- Baseline of the microservices branch (migration step 1, docs/architecture/migration-step-1-monorepo-v1.md):
-- the whole messaging schema in one file, so it moves to its service as it is.
-- It is the schema the old migrations V1..V167 built, taken from a database that ran all of them. Their
-- history and the reasons behind each column stay in Git (tag v1-modular-monolith and the step-0b merge).

CREATE SCHEMA messaging;

CREATE TABLE messaging.conversations (
    id uuid NOT NULL,
    renter_id uuid NOT NULL,
    renter_name character varying(120) NOT NULL,
    renter_last_read_seq bigint DEFAULT 0 NOT NULL,
    renter_last_read_at timestamp(6) without time zone,
    host_id uuid NOT NULL,
    host_name character varying(120) NOT NULL,
    host_last_read_seq bigint DEFAULT 0 NOT NULL,
    host_last_read_at timestamp(6) without time zone,
    last_sequence bigint DEFAULT 0 NOT NULL,
    last_message_preview character varying(200),
    last_message_sender character varying(20),
    last_activity_at timestamp(6) without time zone NOT NULL,
    trips jsonb DEFAULT '[]'::jsonb NOT NULL,
    started_at timestamp(6) without time zone NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE messaging.conversations_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    renter_id uuid,
    renter_name character varying(120),
    renter_last_read_seq bigint,
    renter_last_read_at timestamp(6) without time zone,
    host_id uuid,
    host_name character varying(120),
    host_last_read_seq bigint,
    host_last_read_at timestamp(6) without time zone,
    last_sequence bigint,
    last_message_preview character varying(200),
    last_message_sender character varying(20),
    last_activity_at timestamp(6) without time zone,
    trips jsonb,
    started_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE messaging.messages (
    id uuid NOT NULL,
    conversation_id uuid NOT NULL,
    sequence bigint NOT NULL,
    sender_role character varying(20) NOT NULL,
    sender_id uuid,
    text character varying(2000),
    notice_kind character varying(40),
    notice_for_renter character varying(500),
    notice_for_host character varying(500),
    booking_id uuid,
    source_event_id uuid,
    reactions jsonb DEFAULT '[]'::jsonb NOT NULL,
    sent_at timestamp(6) without time zone NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    photos jsonb DEFAULT '[]'::jsonb NOT NULL,
    awaiting_photos boolean DEFAULT false NOT NULL,
    photo_ids jsonb DEFAULT '[]'::jsonb NOT NULL
);

CREATE TABLE messaging.messages_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    conversation_id uuid,
    sequence bigint,
    sender_role character varying(20),
    sender_id uuid,
    text character varying(2000),
    notice_kind character varying(40),
    notice_for_renter character varying(500),
    notice_for_host character varying(500),
    booking_id uuid,
    source_event_id uuid,
    reactions jsonb,
    sent_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone,
    photos jsonb,
    awaiting_photos boolean,
    photo_ids jsonb
);

CREATE TABLE messaging.participant_images (
    id uuid NOT NULL,
    uploader_role character varying(20) NOT NULL,
    uploader_id uuid NOT NULL,
    spec_version integer NOT NULL,
    width integer NOT NULL,
    height integer NOT NULL,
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
    version bigint DEFAULT 0 NOT NULL,
    status character varying(20) DEFAULT 'READY'::character varying NOT NULL
);

CREATE TABLE messaging.participant_images_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    uploader_role character varying(20),
    uploader_id uuid,
    spec_version integer,
    width integer,
    height integer,
    thumbnail_url character varying(1000),
    small_url character varying(1000),
    medium_url character varying(1000),
    large_url character varying(1000),
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone,
    status character varying(20)
);

CREATE TABLE messaging.participant_names (
    id uuid NOT NULL,
    role character varying(20) NOT NULL,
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

CREATE TABLE messaging.participant_names_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    role character varying(20),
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

CREATE TABLE messaging.participant_photos (
    id uuid NOT NULL,
    role character varying(20) NOT NULL,
    thumbnail_url character varying(1000),
    changed_at timestamp(6) without time zone NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE messaging.participant_photos_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    role character varying(20),
    thumbnail_url character varying(1000),
    changed_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

ALTER TABLE ONLY messaging.conversations_aud
    ADD CONSTRAINT conversations_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY messaging.conversations
    ADD CONSTRAINT conversations_one_per_pair UNIQUE (renter_id, host_id);

ALTER TABLE ONLY messaging.conversations
    ADD CONSTRAINT conversations_pkey PRIMARY KEY (id);

ALTER TABLE ONLY messaging.messages_aud
    ADD CONSTRAINT messages_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY messaging.messages
    ADD CONSTRAINT messages_one_per_source_event UNIQUE (source_event_id);

ALTER TABLE ONLY messaging.messages
    ADD CONSTRAINT messages_pkey PRIMARY KEY (id);

ALTER TABLE ONLY messaging.messages
    ADD CONSTRAINT messages_sequence_in_conversation UNIQUE (conversation_id, sequence);

ALTER TABLE ONLY messaging.participant_images_aud
    ADD CONSTRAINT participant_images_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY messaging.participant_images
    ADD CONSTRAINT participant_images_pkey PRIMARY KEY (id);

ALTER TABLE ONLY messaging.participant_names_aud
    ADD CONSTRAINT participant_names_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY messaging.participant_names
    ADD CONSTRAINT participant_names_pkey PRIMARY KEY (id);

ALTER TABLE ONLY messaging.participant_photos_aud
    ADD CONSTRAINT participant_photos_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY messaging.participant_photos
    ADD CONSTRAINT participant_photos_pkey PRIMARY KEY (id);

CREATE INDEX conversations_host_activity_idx ON messaging.conversations USING btree (host_id, last_activity_at DESC);

CREATE INDEX conversations_renter_activity_idx ON messaging.conversations USING btree (renter_id, last_activity_at DESC);

CREATE INDEX messages_awaiting_photos_idx ON messaging.messages USING btree (sender_id) WHERE awaiting_photos;

ALTER TABLE ONLY messaging.conversations_aud
    ADD CONSTRAINT conversations_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY messaging.messages_aud
    ADD CONSTRAINT messages_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY messaging.participant_images_aud
    ADD CONSTRAINT participant_images_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY messaging.participant_names_aud
    ADD CONSTRAINT participant_names_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY messaging.participant_photos_aud
    ADD CONSTRAINT participant_photos_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);
