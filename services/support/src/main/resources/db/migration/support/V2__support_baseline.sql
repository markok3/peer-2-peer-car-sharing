-- Module support: its tables, their _aud history tables, indexes, constraints and triggers.
-- Baseline of the microservices branch (migration step 1, docs/architecture/migration-step-1-monorepo-v1.md):
-- the whole support schema in one file, so it moves to its service as it is.
-- It is the schema the old migrations V1..V167 built, taken from a database that ran all of them. Their
-- history and the reasons behind each column stay in Git (tag v1-modular-monolith and the step-0b merge).

CREATE SCHEMA support;

CREATE TABLE support.agents (
    id uuid NOT NULL,
    display_name character varying(200) NOT NULL,
    email character varying(320),
    last_seen_at timestamp(6) without time zone NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE support.agents_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    display_name character varying(200),
    email character varying(320),
    last_seen_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE support.case_entries (
    id uuid NOT NULL,
    case_id uuid NOT NULL,
    sequence bigint NOT NULL,
    author_role character varying(10) NOT NULL,
    author_id uuid,
    author_name character varying(200),
    visibility character varying(10) NOT NULL,
    text character varying(5000),
    written_at timestamp(6) without time zone NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    source_event_id uuid,
    photo_ids jsonb DEFAULT '[]'::jsonb NOT NULL,
    CONSTRAINT case_entries_author_check CHECK (((author_role)::text = ANY ((ARRAY['REQUESTER'::character varying, 'AGENT'::character varying, 'SYSTEM'::character varying])::text[]))),
    CONSTRAINT case_entries_text_or_photos CHECK (((text IS NOT NULL) OR (jsonb_array_length(photo_ids) > 0))),
    CONSTRAINT case_entries_visibility_check CHECK (((visibility)::text = ANY ((ARRAY['PUBLIC'::character varying, 'INTERNAL'::character varying])::text[])))
);

CREATE TABLE support.case_entries_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    case_id uuid,
    sequence bigint,
    author_role character varying(10),
    author_id uuid,
    author_name character varying(200),
    visibility character varying(10),
    text character varying(5000),
    written_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone,
    source_event_id uuid,
    photo_ids jsonb
);

CREATE TABLE support.cases (
    id uuid NOT NULL,
    requester_kind character varying(10) NOT NULL,
    requester_id uuid NOT NULL,
    requester_name character varying(200) NOT NULL,
    topic character varying(30) NOT NULL,
    subject character varying(120) NOT NULL,
    trip_booking_id uuid,
    trip_car_name character varying(200),
    trip_start_date date,
    trip_end_date date,
    trip_status character varying(20),
    origin character varying(20) NOT NULL,
    internal boolean DEFAULT false NOT NULL,
    source_event_id uuid,
    priority character varying(10) NOT NULL,
    status character varying(10) NOT NULL,
    status_changed_at timestamp(6) without time zone NOT NULL,
    assignee_id uuid,
    assignee_name character varying(200),
    opened_at timestamp(6) without time zone NOT NULL,
    last_sequence bigint DEFAULT 0 NOT NULL,
    last_public_sequence bigint DEFAULT 0 NOT NULL,
    last_agent_reply_sequence bigint DEFAULT 0 NOT NULL,
    requester_last_read_sequence bigint DEFAULT 0 NOT NULL,
    last_preview character varying(200),
    last_author character varying(10),
    last_activity_at timestamp(6) without time zone NOT NULL,
    awaiting_reply_since timestamp(6) without time zone,
    reply_due_at timestamp(6) without time zone,
    first_replied_at timestamp(6) without time zone,
    solved_at timestamp(6) without time zone,
    closed_at timestamp(6) without time zone,
    satisfaction_rating integer,
    satisfaction_comment character varying(1000),
    satisfaction_rated_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    overdue_reported_for timestamp(6) without time zone,
    priority_set_by_staff boolean DEFAULT false NOT NULL,
    requester_account_state character varying(20),
    restricted_by uuid,
    listing_id uuid,
    listing_car_name character varying(200),
    claim_id uuid,
    CONSTRAINT cases_origin_check CHECK (((origin)::text = ANY ((ARRAY['REQUESTER'::character varying, 'STAFF'::character varying, 'SYSTEM'::character varying])::text[]))),
    CONSTRAINT cases_priority_check CHECK (((priority)::text = ANY ((ARRAY['URGENT'::character varying, 'HIGH'::character varying, 'NORMAL'::character varying, 'LOW'::character varying])::text[]))),
    CONSTRAINT cases_requester_account_state_check CHECK (((requester_account_state)::text = ANY ((ARRAY['SUSPENDED'::character varying, 'TERMINATED'::character varying, 'CLOSED'::character varying])::text[]))),
    CONSTRAINT cases_requester_kind_check CHECK (((requester_kind)::text = ANY ((ARRAY['RENTER'::character varying, 'HOST'::character varying])::text[]))),
    CONSTRAINT cases_satisfaction_check CHECK (((satisfaction_rating >= 1) AND (satisfaction_rating <= 5))),
    CONSTRAINT cases_status_check CHECK (((status)::text = ANY ((ARRAY['NEW'::character varying, 'OPEN'::character varying, 'PENDING'::character varying, 'ON_HOLD'::character varying, 'SOLVED'::character varying, 'CLOSED'::character varying])::text[])))
);

CREATE TABLE support.cases_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    requester_kind character varying(10),
    requester_id uuid,
    requester_name character varying(200),
    topic character varying(30),
    subject character varying(120),
    trip_booking_id uuid,
    trip_car_name character varying(200),
    trip_start_date date,
    trip_end_date date,
    trip_status character varying(20),
    origin character varying(20),
    internal boolean,
    source_event_id uuid,
    priority character varying(10),
    status character varying(10),
    status_changed_at timestamp(6) without time zone,
    assignee_id uuid,
    assignee_name character varying(200),
    opened_at timestamp(6) without time zone,
    last_sequence bigint,
    last_public_sequence bigint,
    last_agent_reply_sequence bigint,
    requester_last_read_sequence bigint,
    last_preview character varying(200),
    last_author character varying(10),
    last_activity_at timestamp(6) without time zone,
    awaiting_reply_since timestamp(6) without time zone,
    reply_due_at timestamp(6) without time zone,
    first_replied_at timestamp(6) without time zone,
    solved_at timestamp(6) without time zone,
    closed_at timestamp(6) without time zone,
    satisfaction_rating integer,
    satisfaction_comment character varying(1000),
    satisfaction_rated_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone,
    overdue_reported_for timestamp(6) without time zone,
    priority_set_by_staff boolean,
    requester_account_state character varying(20),
    restricted_by uuid,
    listing_id uuid,
    listing_car_name character varying(200),
    claim_id uuid
);

CREATE TABLE support.images (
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

CREATE TABLE support.images_aud (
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

CREATE TABLE support.macros (
    id uuid NOT NULL,
    title character varying(80) NOT NULL,
    body character varying(5000) NOT NULL,
    active boolean DEFAULT true NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE support.macros_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    title character varying(80),
    body character varying(5000),
    active boolean,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE support.requester_standings (
    id uuid NOT NULL,
    requester_kind character varying(10) NOT NULL,
    account_id uuid NOT NULL,
    state character varying(20),
    restricted_by uuid,
    appeal_until timestamp(6) without time zone,
    changed_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL,
    first_name character varying(100),
    last_name character varying(100),
    email character varying(320),
    contact_changed_at timestamp(6) without time zone,
    CONSTRAINT requester_standings_kind_check CHECK (((requester_kind)::text = ANY ((ARRAY['RENTER'::character varying, 'HOST'::character varying])::text[]))),
    CONSTRAINT requester_standings_state_check CHECK (((state)::text = ANY ((ARRAY['SUSPENDED'::character varying, 'TERMINATED'::character varying, 'CLOSED'::character varying])::text[])))
);

CREATE TABLE support.requester_standings_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    requester_kind character varying(10),
    account_id uuid,
    state character varying(20),
    restricted_by uuid,
    appeal_until timestamp(6) without time zone,
    changed_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone,
    first_name character varying(100),
    last_name character varying(100),
    email character varying(320),
    contact_changed_at timestamp(6) without time zone
);

ALTER TABLE ONLY support.agents_aud
    ADD CONSTRAINT agents_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY support.agents
    ADD CONSTRAINT agents_pkey PRIMARY KEY (id);

ALTER TABLE ONLY support.case_entries_aud
    ADD CONSTRAINT case_entries_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY support.case_entries
    ADD CONSTRAINT case_entries_pkey PRIMARY KEY (id);

ALTER TABLE ONLY support.case_entries
    ADD CONSTRAINT case_entries_sequence_unique UNIQUE (case_id, sequence);

ALTER TABLE ONLY support.cases_aud
    ADD CONSTRAINT cases_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY support.cases
    ADD CONSTRAINT cases_pkey PRIMARY KEY (id);

ALTER TABLE ONLY support.cases
    ADD CONSTRAINT cases_source_event_unique UNIQUE (source_event_id);

ALTER TABLE ONLY support.images_aud
    ADD CONSTRAINT images_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY support.images
    ADD CONSTRAINT images_pkey PRIMARY KEY (id);

ALTER TABLE ONLY support.macros_aud
    ADD CONSTRAINT macros_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY support.macros
    ADD CONSTRAINT macros_pkey PRIMARY KEY (id);

ALTER TABLE ONLY support.requester_standings
    ADD CONSTRAINT requester_standings_account_unique UNIQUE (requester_kind, account_id);

ALTER TABLE ONLY support.requester_standings_aud
    ADD CONSTRAINT requester_standings_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY support.requester_standings
    ADD CONSTRAINT requester_standings_pkey PRIMARY KEY (id);

CREATE INDEX case_entries_public_idx ON support.case_entries USING btree (case_id, sequence) WHERE ((visibility)::text = 'PUBLIC'::text);

CREATE UNIQUE INDEX case_entries_source_event_unique ON support.case_entries USING btree (source_event_id) WHERE (source_event_id IS NOT NULL);

CREATE INDEX cases_assignee_idx ON support.cases USING btree (assignee_id, status);

CREATE UNIQUE INDEX cases_claim_unique ON support.cases USING btree (claim_id) WHERE (claim_id IS NOT NULL);

CREATE INDEX cases_listing_idx ON support.cases USING btree (listing_id) WHERE (listing_id IS NOT NULL);

CREATE INDEX cases_requester_idx ON support.cases USING btree (requester_kind, requester_id, last_activity_at DESC);

CREATE INDEX cases_solved_idx ON support.cases USING btree (solved_at) WHERE ((status)::text = 'SOLVED'::text);

CREATE INDEX cases_status_changed_idx ON support.cases USING btree (status, status_changed_at);

CREATE INDEX cases_status_due_idx ON support.cases USING btree (status, reply_due_at);

CREATE INDEX cases_trip_booking_idx ON support.cases USING btree (trip_booking_id) WHERE (trip_booking_id IS NOT NULL);

ALTER TABLE ONLY support.agents_aud
    ADD CONSTRAINT agents_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY support.case_entries_aud
    ADD CONSTRAINT case_entries_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY support.case_entries
    ADD CONSTRAINT case_entries_case_id_fkey FOREIGN KEY (case_id) REFERENCES support.cases(id);

ALTER TABLE ONLY support.cases_aud
    ADD CONSTRAINT cases_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY support.images_aud
    ADD CONSTRAINT images_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY support.macros_aud
    ADD CONSTRAINT macros_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY support.requester_standings_aud
    ADD CONSTRAINT requester_standings_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

-- A few starting replies agents can adapt.
INSERT INTO support.macros (id, title, body, active, created_at, created_by)
VALUES ('6f1d6a1e-2b51-4c7a-9a0e-1a2b3c4d5e01', 'Thanks, looking into it',
        'Thanks for getting in touch. I''m looking into this now and will get back to you here as soon as I know more.',
        TRUE, now(), 'SYSTEM'),
       ('6f1d6a1e-2b51-4c7a-9a0e-1a2b3c4d5e02', 'Need more details',
        'Thanks for the details so far. Could you tell me a bit more (what happened, when, and any photos or screenshots that help)? Then I can sort this out for you.',
        TRUE, now(), 'SYSTEM'),
       ('6f1d6a1e-2b51-4c7a-9a0e-1a2b3c4d5e03', 'Solved, anything else?',
        'This should be sorted now. If anything else comes up, just reply here and the case opens again.',
        TRUE, now(), 'SYSTEM');
