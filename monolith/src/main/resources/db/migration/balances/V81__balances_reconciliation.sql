-- Balances, payments plan v3, slice 6: the daily reconciliation of host balances, the ledger and the payment
-- provider's records. provider_transactions is our copy of the provider's balance records (imported once, never
-- changed); reconciliation_runs keeps each run and what it found, for staff.
CREATE TABLE balances.provider_transactions
(
    id           VARCHAR(255) NOT NULL PRIMARY KEY,
    source       VARCHAR(255),
    category     VARCHAR(60)  NOT NULL,
    amount_minor BIGINT       NOT NULL,
    fee_minor    BIGINT       NOT NULL,
    currency     VARCHAR(3)   NOT NULL,
    occurred_at  TIMESTAMP(6) NOT NULL,
    imported_at  TIMESTAMP(6) NOT NULL,
    created_at   TIMESTAMP(6) NOT NULL,
    created_by   VARCHAR(100) NOT NULL,
    updated_at   TIMESTAMP(6),
    updated_by   VARCHAR(100),
    deleted      BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at   TIMESTAMP(6),
    version      BIGINT       NOT NULL DEFAULT 0
);
CREATE INDEX provider_transactions_source_idx ON balances.provider_transactions (source) WHERE source IS NOT NULL;
CREATE INDEX provider_transactions_occurred_idx ON balances.provider_transactions (occurred_at);

CREATE TABLE balances.provider_transactions_aud
(
    rev          BIGINT       NOT NULL REFERENCES audit.revisions (id),
    revtype      SMALLINT,
    id           VARCHAR(255) NOT NULL,
    source       VARCHAR(255),
    category     VARCHAR(60),
    amount_minor BIGINT,
    fee_minor    BIGINT,
    currency     VARCHAR(3),
    occurred_at  TIMESTAMP(6),
    imported_at  TIMESTAMP(6),
    created_at   TIMESTAMP(6),
    created_by   VARCHAR(100),
    updated_at   TIMESTAMP(6),
    updated_by   VARCHAR(100),
    deleted      BOOLEAN,
    deleted_at   TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

CREATE TABLE balances.reconciliation_runs
(
    id                    UUID         NOT NULL PRIMARY KEY,
    window_from           TIMESTAMP(6) NOT NULL,
    window_to             TIMESTAMP(6) NOT NULL,
    provider              VARCHAR(20)  NOT NULL,
    started_at            TIMESTAMP(6) NOT NULL,
    finished_at           TIMESTAMP(6),
    balances_checked      INTEGER      NOT NULL DEFAULT 0,
    transactions_imported INTEGER      NOT NULL DEFAULT 0,
    fees_booked           INTEGER      NOT NULL DEFAULT 0,
    objects_matched       INTEGER      NOT NULL DEFAULT 0,
    issues_dropped        INTEGER      NOT NULL DEFAULT 0,
    created_at            TIMESTAMP(6) NOT NULL,
    created_by            VARCHAR(100) NOT NULL,
    updated_at            TIMESTAMP(6),
    updated_by            VARCHAR(100),
    deleted               BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at            TIMESTAMP(6),
    version               BIGINT       NOT NULL DEFAULT 0,
    CHECK (window_from < window_to)
);
CREATE INDEX reconciliation_runs_window_idx ON balances.reconciliation_runs (window_to DESC)
    WHERE finished_at IS NOT NULL;

CREATE TABLE balances.reconciliation_runs_aud
(
    rev                   BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype               SMALLINT,
    id                    UUID   NOT NULL,
    window_from           TIMESTAMP(6),
    window_to             TIMESTAMP(6),
    provider              VARCHAR(20),
    started_at            TIMESTAMP(6),
    finished_at           TIMESTAMP(6),
    balances_checked      INTEGER,
    transactions_imported INTEGER,
    fees_booked           INTEGER,
    objects_matched       INTEGER,
    issues_dropped        INTEGER,
    created_at            TIMESTAMP(6),
    created_by            VARCHAR(100),
    updated_at            TIMESTAMP(6),
    updated_by            VARCHAR(100),
    deleted               BOOLEAN,
    deleted_at            TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

-- What a run found (kept with the run; at most 500 per run).
CREATE TABLE balances.reconciliation_issues
(
    run_id         UUID         NOT NULL REFERENCES balances.reconciliation_runs (id),
    line           INTEGER      NOT NULL CHECK (line >= 0),
    kind           VARCHAR(30)  NOT NULL CHECK (kind IN ('BALANCE_REBUILT', 'NOT_IN_LEDGER', 'AMOUNT_MISMATCH',
                                                         'NOT_AT_PROVIDER')),
    reference      VARCHAR(255) NOT NULL,
    expected_minor BIGINT       NOT NULL,
    actual_minor   BIGINT       NOT NULL,
    currency       VARCHAR(3),
    detail         VARCHAR(500),
    PRIMARY KEY (run_id, line)
);
