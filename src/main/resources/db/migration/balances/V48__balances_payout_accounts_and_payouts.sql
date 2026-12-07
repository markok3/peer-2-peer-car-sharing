-- Balances, payments plan v3, slice 5 (section 4.4): hosts' payout accounts at the provider and the payout of each
-- released earning. Bank and identity details stay with the provider; only opaque references are kept here.

-- Where a host is paid (one per host). Its state only ever comes from the provider.
CREATE TABLE balances.payout_accounts
(
    host_id          UUID         NOT NULL PRIMARY KEY,
    provider_ref     VARCHAR(255) NOT NULL UNIQUE,
    status           VARCHAR(20)  NOT NULL CHECK (status IN ('ONBOARDING', 'READY', 'RESTRICTED')),
    requirements_due INTEGER      NOT NULL DEFAULT 0 CHECK (requirements_due >= 0),
    opened_at        TIMESTAMP(6) NOT NULL,
    ready_since      TIMESTAMP(6),
    checked_at       TIMESTAMP(6),
    created_at       TIMESTAMP(6) NOT NULL,
    created_by       VARCHAR(100) NOT NULL,
    updated_at       TIMESTAMP(6),
    updated_by       VARCHAR(100),
    deleted          BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at       TIMESTAMP(6),
    version          BIGINT       NOT NULL DEFAULT 0
);

CREATE TABLE balances.payout_accounts_aud
(
    rev              BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype          SMALLINT,
    host_id          UUID   NOT NULL,
    provider_ref     VARCHAR(255),
    status           VARCHAR(20),
    requirements_due INTEGER,
    opened_at        TIMESTAMP(6),
    ready_since      TIMESTAMP(6),
    checked_at       TIMESTAMP(6),
    created_at       TIMESTAMP(6),
    created_by       VARCHAR(100),
    updated_at       TIMESTAMP(6),
    updated_by       VARCHAR(100),
    deleted          BOOLEAN,
    deleted_at       TIMESTAMP(6),
    PRIMARY KEY (rev, host_id)
);

-- One payout per earning. The attempt number is part of the provider's idempotency key.
CREATE TABLE balances.payouts
(
    id              UUID         NOT NULL PRIMARY KEY,
    host_id         UUID         NOT NULL,
    earning_id      UUID         NOT NULL UNIQUE REFERENCES balances.host_earnings (id),
    booking_id      UUID         NOT NULL,
    amount_minor    BIGINT       NOT NULL CHECK (amount_minor >= 0),
    currency        VARCHAR(3)   NOT NULL,
    destination_ref VARCHAR(255),
    source_ref      VARCHAR(255),
    status          VARCHAR(20)  NOT NULL CHECK (status IN ('REQUESTED', 'SENT', 'FAILED', 'OFFSET')),
    attempts        INTEGER      NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    transfer_ref    VARCHAR(255) UNIQUE,
    requested_at    TIMESTAMP(6) NOT NULL,
    sent_at         TIMESTAMP(6),
    failed_at       TIMESTAMP(6),
    failure_reason  VARCHAR(300),
    created_at      TIMESTAMP(6) NOT NULL,
    created_by      VARCHAR(100) NOT NULL,
    updated_at      TIMESTAMP(6),
    updated_by      VARCHAR(100),
    deleted         BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at      TIMESTAMP(6),
    version         BIGINT       NOT NULL DEFAULT 0,
    CHECK ((status = 'OFFSET') = (amount_minor = 0)),
    CHECK (status = 'OFFSET' OR destination_ref IS NOT NULL),
    CHECK (status <> 'SENT' OR transfer_ref IS NOT NULL)
);
CREATE INDEX payouts_host_idx ON balances.payouts (host_id, requested_at DESC);
CREATE INDEX payouts_open_idx ON balances.payouts (host_id) WHERE status IN ('REQUESTED', 'FAILED');

CREATE TABLE balances.payouts_aud
(
    rev             BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype         SMALLINT,
    id              UUID   NOT NULL,
    host_id         UUID,
    earning_id      UUID,
    booking_id      UUID,
    amount_minor    BIGINT,
    currency        VARCHAR(3),
    destination_ref VARCHAR(255),
    source_ref      VARCHAR(255),
    status          VARCHAR(20),
    attempts        INTEGER,
    transfer_ref    VARCHAR(255),
    requested_at    TIMESTAMP(6),
    sent_at         TIMESTAMP(6),
    failed_at       TIMESTAMP(6),
    failure_reason  VARCHAR(300),
    created_at      TIMESTAMP(6),
    created_by      VARCHAR(100),
    updated_at      TIMESTAMP(6),
    updated_by      VARCHAR(100),
    deleted         BOOLEAN,
    deleted_at      TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

-- Payout account events already handled (one row per provider event id).
CREATE TABLE balances.processed_gateway_events
(
    id          VARCHAR(255) NOT NULL PRIMARY KEY,
    type        VARCHAR(100) NOT NULL,
    received_at TIMESTAMP(6) NOT NULL,
    created_at  TIMESTAMP(6) NOT NULL,
    created_by  VARCHAR(100) NOT NULL,
    updated_at  TIMESTAMP(6),
    updated_by  VARCHAR(100),
    deleted     BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at  TIMESTAMP(6),
    version     BIGINT       NOT NULL DEFAULT 0
);

CREATE TABLE balances.processed_gateway_events_aud
(
    rev         BIGINT       NOT NULL REFERENCES audit.revisions (id),
    revtype     SMALLINT,
    id          VARCHAR(255) NOT NULL,
    type        VARCHAR(100),
    received_at TIMESTAMP(6),
    created_at  TIMESTAMP(6),
    created_by  VARCHAR(100),
    updated_at  TIMESTAMP(6),
    updated_by  VARCHAR(100),
    deleted     BOOLEAN,
    deleted_at  TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

-- An earning keeps the renter's charged money at the provider (the payout's source) and when it was paid out.
ALTER TABLE balances.host_earnings
    ADD COLUMN source_charge_ref VARCHAR(255),
    ADD COLUMN paid_out_at       TIMESTAMP(6);
ALTER TABLE balances.host_earnings_aud
    ADD COLUMN source_charge_ref VARCHAR(255),
    ADD COLUMN paid_out_at       TIMESTAMP(6);

-- A PAYOUT_SENT entry names its payout. (The ledger's append-only triggers refuse UPDATE, not ALTER TABLE.)
ALTER TABLE balances.journal_entries
    ADD COLUMN payout_id UUID;
CREATE UNIQUE INDEX journal_entries_one_payout_uq ON balances.journal_entries (payout_id) WHERE payout_id IS NOT NULL;
