-- Migration step 0b (docs/architecture/migration-step-0b-contact-copies-v1.md): Notifications stops being stateless.
-- It keeps its own copy of how to reach renters and hosts (RenterContactDetailsChanged, HostContactDetailsChanged)
-- and support agents (AgentContactDetailsChanged) instead of asking Renters, Hosts and Support when it sends.
CREATE SCHEMA IF NOT EXISTS notifications;

CREATE TABLE notifications.recipient_contacts
(
    id                    UUID         NOT NULL PRIMARY KEY,
    kind                  VARCHAR(20)  NOT NULL,
    account_id            UUID         NOT NULL,
    email                 VARCHAR(320) NOT NULL,
    first_name            VARCHAR(100),
    trip_update_emails    BOOLEAN      NOT NULL,
    tips_and_offer_emails BOOLEAN      NOT NULL,
    mobile_number         VARCHAR(20),
    trip_update_texts     BOOLEAN      NOT NULL,
    closed                BOOLEAN      NOT NULL,
    changed_at            TIMESTAMP(6) NOT NULL,
    created_at            TIMESTAMP(6) NOT NULL,
    created_by            VARCHAR(100) NOT NULL,
    updated_at            TIMESTAMP(6),
    updated_by            VARCHAR(100),
    deleted               BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at            TIMESTAMP(6),
    version               BIGINT       NOT NULL DEFAULT 0
);

CREATE TABLE notifications.recipient_contacts_aud
(
    rev                   BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype               SMALLINT,
    id                    UUID   NOT NULL,
    kind                  VARCHAR(20),
    account_id            UUID,
    email                 VARCHAR(320),
    first_name            VARCHAR(100),
    trip_update_emails    BOOLEAN,
    tips_and_offer_emails BOOLEAN,
    mobile_number         VARCHAR(20),
    trip_update_texts     BOOLEAN,
    closed                BOOLEAN,
    changed_at            TIMESTAMP(6),
    created_at            TIMESTAMP(6),
    created_by            VARCHAR(100),
    updated_at            TIMESTAMP(6),
    updated_by            VARCHAR(100),
    deleted               BOOLEAN,
    deleted_at            TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

CREATE TABLE notifications.agent_contacts
(
    id         UUID         NOT NULL PRIMARY KEY,
    name       VARCHAR(200),
    email      VARCHAR(320),
    changed_at TIMESTAMP(6) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at TIMESTAMP(6),
    updated_by VARCHAR(100),
    deleted    BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP(6),
    version    BIGINT       NOT NULL DEFAULT 0
);

CREATE TABLE notifications.agent_contacts_aud
(
    rev        BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype    SMALLINT,
    id         UUID   NOT NULL,
    name       VARCHAR(200),
    email      VARCHAR(320),
    changed_at TIMESTAMP(6),
    created_at TIMESTAMP(6),
    created_by VARCHAR(100),
    updated_at TIMESTAMP(6),
    updated_by VARCHAR(100),
    deleted    BOOLEAN,
    deleted_at TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);
