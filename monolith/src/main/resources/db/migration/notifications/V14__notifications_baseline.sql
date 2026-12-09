-- Module notifications: its tables, their _aud history tables, indexes, constraints and triggers.
-- Baseline of the microservices branch (migration step 1, docs/architecture/migration-step-1-monorepo-v1.md):
-- the whole notifications schema in one file, so it moves to its service as it is.
-- It is the schema the old migrations V1..V167 built, taken from a database that ran all of them. Their
-- history and the reasons behind each column stay in Git (tag v1-modular-monolith and the step-0b merge).

CREATE SCHEMA notifications;

CREATE TABLE notifications.agent_contacts (
    id uuid NOT NULL,
    name character varying(200),
    email character varying(320),
    changed_at timestamp(6) without time zone NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE notifications.agent_contacts_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    name character varying(200),
    email character varying(320),
    changed_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

CREATE TABLE notifications.recipient_contacts (
    id uuid NOT NULL,
    kind character varying(20) NOT NULL,
    account_id uuid NOT NULL,
    email character varying(320) NOT NULL,
    first_name character varying(100),
    trip_update_emails boolean NOT NULL,
    tips_and_offer_emails boolean NOT NULL,
    mobile_number character varying(20),
    trip_update_texts boolean NOT NULL,
    closed boolean NOT NULL,
    changed_at timestamp(6) without time zone NOT NULL,
    created_at timestamp(6) without time zone NOT NULL,
    created_by character varying(100) NOT NULL,
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean DEFAULT false NOT NULL,
    deleted_at timestamp(6) without time zone,
    version bigint DEFAULT 0 NOT NULL
);

CREATE TABLE notifications.recipient_contacts_aud (
    rev bigint NOT NULL,
    revtype smallint,
    id uuid NOT NULL,
    kind character varying(20),
    account_id uuid,
    email character varying(320),
    first_name character varying(100),
    trip_update_emails boolean,
    tips_and_offer_emails boolean,
    mobile_number character varying(20),
    trip_update_texts boolean,
    closed boolean,
    changed_at timestamp(6) without time zone,
    created_at timestamp(6) without time zone,
    created_by character varying(100),
    updated_at timestamp(6) without time zone,
    updated_by character varying(100),
    deleted boolean,
    deleted_at timestamp(6) without time zone
);

ALTER TABLE ONLY notifications.agent_contacts_aud
    ADD CONSTRAINT agent_contacts_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY notifications.agent_contacts
    ADD CONSTRAINT agent_contacts_pkey PRIMARY KEY (id);

ALTER TABLE ONLY notifications.recipient_contacts_aud
    ADD CONSTRAINT recipient_contacts_aud_pkey PRIMARY KEY (rev, id);

ALTER TABLE ONLY notifications.recipient_contacts
    ADD CONSTRAINT recipient_contacts_pkey PRIMARY KEY (id);

ALTER TABLE ONLY notifications.agent_contacts_aud
    ADD CONSTRAINT agent_contacts_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);

ALTER TABLE ONLY notifications.recipient_contacts_aud
    ADD CONSTRAINT recipient_contacts_aud_rev_fkey FOREIGN KEY (rev) REFERENCES audit.revisions(id);
