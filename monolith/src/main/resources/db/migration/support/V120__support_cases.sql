-- Support v2 (docs/support/support-system-v2-plan-in-app-messaging.md): cases with their in-app thread, support
-- agents (staff realm accounts) and saved replies. Own schema; requester_id, assignee_id and trip_booking_id are ids
-- from other modules (or the staff realm), never foreign keys. Versions V120-V129 are kept for Support.
CREATE SCHEMA IF NOT EXISTS support;

CREATE TABLE support.cases
(
    id                           UUID          NOT NULL PRIMARY KEY,
    requester_kind               VARCHAR(10)   NOT NULL,
    requester_id                 UUID          NOT NULL,
    requester_name               VARCHAR(200)  NOT NULL,
    topic                        VARCHAR(30)   NOT NULL,
    subject                      VARCHAR(120)  NOT NULL,
    trip_booking_id              UUID,
    trip_car_name                VARCHAR(200),
    trip_start_date              DATE,
    trip_end_date                DATE,
    trip_status                  VARCHAR(20),
    origin                       VARCHAR(20)   NOT NULL,
    internal                     BOOLEAN       NOT NULL DEFAULT FALSE,
    source_event_id              UUID,
    priority                     VARCHAR(10)   NOT NULL,
    status                       VARCHAR(10)   NOT NULL,
    status_changed_at            TIMESTAMP(6)  NOT NULL,
    assignee_id                  UUID,
    assignee_name                VARCHAR(200),
    opened_at                    TIMESTAMP(6)  NOT NULL,
    last_sequence                BIGINT        NOT NULL DEFAULT 0,
    last_public_sequence         BIGINT        NOT NULL DEFAULT 0,
    last_agent_reply_sequence    BIGINT        NOT NULL DEFAULT 0,
    requester_last_read_sequence BIGINT        NOT NULL DEFAULT 0,
    last_preview                 VARCHAR(200),
    last_author                  VARCHAR(10),
    last_activity_at             TIMESTAMP(6)  NOT NULL,
    awaiting_reply_since         TIMESTAMP(6),
    reply_due_at                 TIMESTAMP(6),
    first_replied_at             TIMESTAMP(6),
    solved_at                    TIMESTAMP(6),
    closed_at                    TIMESTAMP(6),
    satisfaction_rating          INTEGER,
    satisfaction_comment         VARCHAR(1000),
    satisfaction_rated_at        TIMESTAMP(6),
    created_at                   TIMESTAMP(6)  NOT NULL,
    created_by                   VARCHAR(100)  NOT NULL,
    updated_at                   TIMESTAMP(6),
    updated_by                   VARCHAR(100),
    deleted                      BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at                   TIMESTAMP(6),
    version                      BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT cases_requester_kind_check CHECK (requester_kind IN ('RENTER', 'HOST')),
    CONSTRAINT cases_origin_check CHECK (origin IN ('REQUESTER', 'STAFF', 'SYSTEM')),
    CONSTRAINT cases_priority_check CHECK (priority IN ('URGENT', 'HIGH', 'NORMAL', 'LOW')),
    CONSTRAINT cases_status_check CHECK (status IN ('NEW', 'OPEN', 'PENDING', 'ON_HOLD', 'SOLVED', 'CLOSED')),
    CONSTRAINT cases_satisfaction_check CHECK (satisfaction_rating BETWEEN 1 AND 5),
    -- An event opens at most one internal case (listeners are idempotent).
    CONSTRAINT cases_source_event_unique UNIQUE (source_event_id)
);
-- A requester's own cases (and the active-case limit), the staff queues sorted by due time, the housekeeping job.
CREATE INDEX cases_requester_idx ON support.cases (requester_kind, requester_id, last_activity_at DESC);
CREATE INDEX cases_status_due_idx ON support.cases (status, reply_due_at);
CREATE INDEX cases_assignee_idx ON support.cases (assignee_id, status);
CREATE INDEX cases_status_changed_idx ON support.cases (status, status_changed_at);
CREATE INDEX cases_solved_idx ON support.cases (solved_at) WHERE status = 'SOLVED';

CREATE TABLE support.cases_aud
(
    rev                          BIGINT        NOT NULL REFERENCES audit.revisions (id),
    revtype                      SMALLINT,
    id                           UUID          NOT NULL,
    requester_kind               VARCHAR(10),
    requester_id                 UUID,
    requester_name               VARCHAR(200),
    topic                        VARCHAR(30),
    subject                      VARCHAR(120),
    trip_booking_id              UUID,
    trip_car_name                VARCHAR(200),
    trip_start_date              DATE,
    trip_end_date                DATE,
    trip_status                  VARCHAR(20),
    origin                       VARCHAR(20),
    internal                     BOOLEAN,
    source_event_id              UUID,
    priority                     VARCHAR(10),
    status                       VARCHAR(10),
    status_changed_at            TIMESTAMP(6),
    assignee_id                  UUID,
    assignee_name                VARCHAR(200),
    opened_at                    TIMESTAMP(6),
    last_sequence                BIGINT,
    last_public_sequence         BIGINT,
    last_agent_reply_sequence    BIGINT,
    requester_last_read_sequence BIGINT,
    last_preview                 VARCHAR(200),
    last_author                  VARCHAR(10),
    last_activity_at             TIMESTAMP(6),
    awaiting_reply_since         TIMESTAMP(6),
    reply_due_at                 TIMESTAMP(6),
    first_replied_at             TIMESTAMP(6),
    solved_at                    TIMESTAMP(6),
    closed_at                    TIMESTAMP(6),
    satisfaction_rating          INTEGER,
    satisfaction_comment         VARCHAR(1000),
    satisfaction_rated_at        TIMESTAMP(6),
    created_at                   TIMESTAMP(6),
    created_by                   VARCHAR(100),
    updated_at                   TIMESTAMP(6),
    updated_by                   VARCHAR(100),
    deleted                      BOOLEAN,
    deleted_at                   TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

-- The thread: the requester's and agents' messages, internal notes and system lines, numbered per case.
CREATE TABLE support.case_entries
(
    id          UUID          NOT NULL PRIMARY KEY,
    case_id     UUID          NOT NULL REFERENCES support.cases (id),
    sequence    BIGINT        NOT NULL,
    author_role VARCHAR(10)   NOT NULL,
    author_id   UUID,
    author_name VARCHAR(200),
    visibility  VARCHAR(10)   NOT NULL,
    text        VARCHAR(5000) NOT NULL,
    written_at  TIMESTAMP(6)  NOT NULL,
    created_at  TIMESTAMP(6)  NOT NULL,
    created_by  VARCHAR(100)  NOT NULL,
    updated_at  TIMESTAMP(6),
    updated_by  VARCHAR(100),
    deleted     BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at  TIMESTAMP(6),
    version     BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT case_entries_sequence_unique UNIQUE (case_id, sequence),
    CONSTRAINT case_entries_author_check CHECK (author_role IN ('REQUESTER', 'AGENT', 'SYSTEM')),
    CONSTRAINT case_entries_visibility_check CHECK (visibility IN ('PUBLIC', 'INTERNAL'))
);
CREATE INDEX case_entries_public_idx ON support.case_entries (case_id, sequence) WHERE visibility = 'PUBLIC';

CREATE TABLE support.case_entries_aud
(
    rev         BIGINT        NOT NULL REFERENCES audit.revisions (id),
    revtype     SMALLINT,
    id          UUID          NOT NULL,
    case_id     UUID,
    sequence    BIGINT,
    author_role VARCHAR(10),
    author_id   UUID,
    author_name VARCHAR(200),
    visibility  VARCHAR(10),
    text        VARCHAR(5000),
    written_at  TIMESTAMP(6),
    created_at  TIMESTAMP(6),
    created_by  VARCHAR(100),
    updated_at  TIMESTAMP(6),
    updated_by  VARCHAR(100),
    deleted     BOOLEAN,
    deleted_at  TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

-- Staff members who worked in the console (id = the staff realm's sub).
CREATE TABLE support.agents
(
    id           UUID          NOT NULL PRIMARY KEY,
    display_name VARCHAR(200)  NOT NULL,
    email        VARCHAR(320),
    last_seen_at TIMESTAMP(6)  NOT NULL,
    created_at   TIMESTAMP(6)  NOT NULL,
    created_by   VARCHAR(100)  NOT NULL,
    updated_at   TIMESTAMP(6),
    updated_by   VARCHAR(100),
    deleted      BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at   TIMESTAMP(6),
    version      BIGINT        NOT NULL DEFAULT 0
);

CREATE TABLE support.agents_aud
(
    rev          BIGINT        NOT NULL REFERENCES audit.revisions (id),
    revtype      SMALLINT,
    id           UUID          NOT NULL,
    display_name VARCHAR(200),
    email        VARCHAR(320),
    last_seen_at TIMESTAMP(6),
    created_at   TIMESTAMP(6),
    created_by   VARCHAR(100),
    updated_at   TIMESTAMP(6),
    updated_by   VARCHAR(100),
    deleted      BOOLEAN,
    deleted_at   TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

-- Saved replies; retired ones stay (active = false).
CREATE TABLE support.macros
(
    id         UUID          NOT NULL PRIMARY KEY,
    title      VARCHAR(80)   NOT NULL,
    body       VARCHAR(5000) NOT NULL,
    active     BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at TIMESTAMP(6)  NOT NULL,
    created_by VARCHAR(100)  NOT NULL,
    updated_at TIMESTAMP(6),
    updated_by VARCHAR(100),
    deleted    BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP(6),
    version    BIGINT        NOT NULL DEFAULT 0
);

CREATE TABLE support.macros_aud
(
    rev        BIGINT        NOT NULL REFERENCES audit.revisions (id),
    revtype    SMALLINT,
    id         UUID          NOT NULL,
    title      VARCHAR(80),
    body       VARCHAR(5000),
    active     BOOLEAN,
    created_at TIMESTAMP(6),
    created_by VARCHAR(100),
    updated_at TIMESTAMP(6),
    updated_by VARCHAR(100),
    deleted    BOOLEAN,
    deleted_at TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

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
