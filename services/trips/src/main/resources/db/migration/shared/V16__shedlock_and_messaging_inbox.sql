-- Migration step 3 (docs/architecture/migration-step-3-platform-plumbing-v1.md): technical tables of the platform
-- library, the same in every deployable (shared-lib/platform/migration-template/V1__platform.sql).

-- ShedLock: a scheduled job runs on one instance at a time. One row per job, created on its first run.
CREATE TABLE public.shedlock
(
    name       VARCHAR(64)  NOT NULL PRIMARY KEY,
    lock_until TIMESTAMPTZ  NOT NULL,
    locked_at  TIMESTAMPTZ  NOT NULL,
    locked_by  VARCHAR(255) NOT NULL
);

-- The inbound relay's inbox: every event read back from Kafka, by its event id. A record delivered again finds its
-- id here and is skipped. Rows are never updated or deleted (a later step may prune old ones by received_at).
CREATE TABLE public.messaging_inbox
(
    event_id        UUID         NOT NULL PRIMARY KEY,
    event_type      VARCHAR(200) NOT NULL,
    topic           VARCHAR(249) NOT NULL,
    kafka_partition INTEGER      NOT NULL,
    kafka_offset    BIGINT       NOT NULL,
    received_at     TIMESTAMPTZ  NOT NULL DEFAULT now()
);
