-- Messaging (docs/messaging/messaging-v1-plan.md): one conversation per renter and host, opened by Booking's events.
-- Own schema; renter_id, host_id and booking_id are ids from other modules, never foreign keys.
CREATE SCHEMA IF NOT EXISTS messaging;

CREATE TABLE messaging.conversations
(
    id                   UUID         NOT NULL PRIMARY KEY,
    renter_id            UUID         NOT NULL,
    renter_name          VARCHAR(120) NOT NULL,
    renter_last_read_seq BIGINT       NOT NULL DEFAULT 0,
    renter_last_read_at  TIMESTAMP(6),
    host_id              UUID         NOT NULL,
    host_name            VARCHAR(120) NOT NULL,
    host_last_read_seq   BIGINT       NOT NULL DEFAULT 0,
    host_last_read_at    TIMESTAMP(6),
    last_sequence        BIGINT       NOT NULL DEFAULT 0,
    last_message_preview VARCHAR(200),
    last_message_sender  VARCHAR(20),
    last_activity_at     TIMESTAMP(6) NOT NULL,
    trips                JSONB        NOT NULL DEFAULT '[]',
    started_at           TIMESTAMP(6) NOT NULL,
    created_at           TIMESTAMP(6) NOT NULL,
    created_by           VARCHAR(100) NOT NULL,
    updated_at           TIMESTAMP(6),
    updated_by           VARCHAR(100),
    deleted              BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at           TIMESTAMP(6),
    version              BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT conversations_one_per_pair UNIQUE (renter_id, host_id)
);
CREATE INDEX conversations_renter_activity_idx ON messaging.conversations (renter_id, last_activity_at DESC);
CREATE INDEX conversations_host_activity_idx ON messaging.conversations (host_id, last_activity_at DESC);

CREATE TABLE messaging.conversations_aud
(
    rev                  BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype              SMALLINT,
    id                   UUID   NOT NULL,
    renter_id            UUID,
    renter_name          VARCHAR(120),
    renter_last_read_seq BIGINT,
    renter_last_read_at  TIMESTAMP(6),
    host_id              UUID,
    host_name            VARCHAR(120),
    host_last_read_seq   BIGINT,
    host_last_read_at    TIMESTAMP(6),
    last_sequence        BIGINT,
    last_message_preview VARCHAR(200),
    last_message_sender  VARCHAR(20),
    last_activity_at     TIMESTAMP(6),
    trips                JSONB,
    started_at           TIMESTAMP(6),
    created_at           TIMESTAMP(6),
    created_by           VARCHAR(100),
    updated_at           TIMESTAMP(6),
    updated_by           VARCHAR(100),
    deleted              BOOLEAN,
    deleted_at           TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

-- Messages of a conversation, numbered 1, 2, 3... by the conversation (the history's cursor).
-- System notices keep one text per side and the booking event they came from (source_event_id), so a redelivered
-- event never posts the same notice twice.
CREATE TABLE messaging.messages
(
    id                UUID         NOT NULL PRIMARY KEY,
    conversation_id   UUID         NOT NULL,
    sequence          BIGINT       NOT NULL,
    sender_role       VARCHAR(20)  NOT NULL,
    sender_id         UUID,
    text              VARCHAR(2000),
    notice_kind       VARCHAR(40),
    notice_for_renter VARCHAR(500),
    notice_for_host   VARCHAR(500),
    booking_id        UUID,
    source_event_id   UUID,
    reactions         JSONB        NOT NULL DEFAULT '[]',
    sent_at           TIMESTAMP(6) NOT NULL,
    created_at        TIMESTAMP(6) NOT NULL,
    created_by        VARCHAR(100) NOT NULL,
    updated_at        TIMESTAMP(6),
    updated_by        VARCHAR(100),
    deleted           BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at        TIMESTAMP(6),
    version           BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT messages_sequence_in_conversation UNIQUE (conversation_id, sequence),
    CONSTRAINT messages_one_per_source_event UNIQUE (source_event_id)
);

CREATE TABLE messaging.messages_aud
(
    rev               BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype           SMALLINT,
    id                UUID   NOT NULL,
    conversation_id   UUID,
    sequence          BIGINT,
    sender_role       VARCHAR(20),
    sender_id         UUID,
    text              VARCHAR(2000),
    notice_kind       VARCHAR(40),
    notice_for_renter VARCHAR(500),
    notice_for_host   VARCHAR(500),
    booking_id        UUID,
    source_event_id   UUID,
    reactions         JSONB,
    sent_at           TIMESTAMP(6),
    created_at        TIMESTAMP(6),
    created_by        VARCHAR(100),
    updated_at        TIMESTAMP(6),
    updated_by        VARCHAR(100),
    deleted           BOOLEAN,
    deleted_at        TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);
