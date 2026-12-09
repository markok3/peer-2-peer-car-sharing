-- Balances module, payments plan v3, slice 4 (docs/payments/payments-v3-plan-stripe-checked.md, section 4): the
-- platform's double-entry ledger, each host's running balance and the host's earning from each charged trip.
-- Amounts in minor units (cents). Other contexts' ids (host, booking, trip payment, refund) are opaque copies.
CREATE SCHEMA IF NOT EXISTS balances;

-- The ledger. Append-only: entries and postings are never changed or deleted (not even soft-deleted; the triggers
-- below refuse it). A mistake is corrected by a new ADJUSTMENT entry. One entry per fact (idempotency_key).
CREATE TABLE balances.journal_entries
(
    id              UUID         NOT NULL PRIMARY KEY,
    idempotency_key VARCHAR(120) NOT NULL UNIQUE,
    type            VARCHAR(30)  NOT NULL CHECK (type IN ('TRIP_CHARGED', 'EARNING_RELEASED', 'TRIP_REFUNDED',
                                                          'PAYOUT_SENT', 'ADJUSTMENT')),
    occurred_at     TIMESTAMP(6) NOT NULL,
    currency        VARCHAR(3)   NOT NULL,
    host_id         UUID,
    booking_id      UUID,
    trip_payment_id UUID,
    refund_id       UUID,
    earning_id      UUID,
    created_at      TIMESTAMP(6) NOT NULL,
    created_by      VARCHAR(100) NOT NULL,
    updated_at      TIMESTAMP(6),
    updated_by      VARCHAR(100),
    deleted         BOOLEAN      NOT NULL DEFAULT FALSE CHECK (deleted = FALSE),
    deleted_at      TIMESTAMP(6),
    version         BIGINT       NOT NULL DEFAULT 0
);
CREATE INDEX journal_entries_host_idx ON balances.journal_entries (host_id, occurred_at);
CREATE INDEX journal_entries_booking_idx ON balances.journal_entries (booking_id);

-- Debit +, credit -, never zero; the postings of one entry sum to zero (checked by the aggregate and below).
CREATE TABLE balances.postings
(
    entry_id     UUID        NOT NULL REFERENCES balances.journal_entries (id),
    line         INTEGER     NOT NULL CHECK (line >= 0),
    account      VARCHAR(60) NOT NULL,
    amount_minor BIGINT      NOT NULL CHECK (amount_minor <> 0),
    PRIMARY KEY (entry_id, line)
);
CREATE INDEX postings_account_idx ON balances.postings (account);

CREATE FUNCTION balances.refuse_ledger_change() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    RAISE EXCEPTION 'The ledger is append-only: % on % is not allowed', TG_OP, TG_TABLE_NAME;
END;
$$;

CREATE TRIGGER journal_entries_append_only
    BEFORE UPDATE OR DELETE ON balances.journal_entries
    FOR EACH ROW EXECUTE FUNCTION balances.refuse_ledger_change();
CREATE TRIGGER journal_entries_no_truncate
    BEFORE TRUNCATE ON balances.journal_entries
    FOR EACH STATEMENT EXECUTE FUNCTION balances.refuse_ledger_change();
CREATE TRIGGER postings_append_only
    BEFORE UPDATE OR DELETE ON balances.postings
    FOR EACH ROW EXECUTE FUNCTION balances.refuse_ledger_change();
CREATE TRIGGER postings_no_truncate
    BEFORE TRUNCATE ON balances.postings
    FOR EACH STATEMENT EXECUTE FUNCTION balances.refuse_ledger_change();

-- Every entry balances: checked when the transaction commits, after all its postings are in.
CREATE FUNCTION balances.check_entry_balanced() RETURNS trigger
    LANGUAGE plpgsql AS
$$
BEGIN
    IF (SELECT COALESCE(SUM(amount_minor), 0) FROM balances.postings WHERE entry_id = NEW.id) <> 0
        OR (SELECT COUNT(*) FROM balances.postings WHERE entry_id = NEW.id) < 2 THEN
        RAISE EXCEPTION 'Ledger entry % does not balance', NEW.id;
    END IF;
    RETURN NULL;
END;
$$;

CREATE CONSTRAINT TRIGGER journal_entries_balanced
    AFTER INSERT ON balances.journal_entries
    DEFERRABLE INITIALLY DEFERRED
    FOR EACH ROW EXECUTE FUNCTION balances.check_entry_balanced();

-- What the platform owes each host, per currency: the running total of the host's ledger accounts.
CREATE TABLE balances.host_balances
(
    host_id         UUID         NOT NULL,
    currency        VARCHAR(3)   NOT NULL,
    pending_minor   BIGINT       NOT NULL DEFAULT 0 CHECK (pending_minor >= 0),
    available_minor BIGINT       NOT NULL DEFAULT 0,
    paid_out_minor  BIGINT       NOT NULL DEFAULT 0 CHECK (paid_out_minor >= 0),
    last_entry_at   TIMESTAMP(6),
    frozen          BOOLEAN      NOT NULL DEFAULT FALSE,
    frozen_reason   VARCHAR(300),
    created_at      TIMESTAMP(6) NOT NULL,
    created_by      VARCHAR(100) NOT NULL,
    updated_at      TIMESTAMP(6),
    updated_by      VARCHAR(100),
    deleted         BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at      TIMESTAMP(6),
    version         BIGINT       NOT NULL DEFAULT 0,
    PRIMARY KEY (host_id, currency)
);

CREATE TABLE balances.host_balances_aud
(
    rev             BIGINT     NOT NULL REFERENCES audit.revisions (id),
    revtype         SMALLINT,
    host_id         UUID       NOT NULL,
    currency        VARCHAR(3) NOT NULL,
    pending_minor   BIGINT,
    available_minor BIGINT,
    paid_out_minor  BIGINT,
    last_entry_at   TIMESTAMP(6),
    frozen          BOOLEAN,
    frozen_reason   VARCHAR(300),
    created_at      TIMESTAMP(6),
    created_by      VARCHAR(100),
    updated_at      TIMESTAMP(6),
    updated_by      VARCHAR(100),
    deleted         BOOLEAN,
    deleted_at      TIMESTAMP(6),
    PRIMARY KEY (rev, host_id, currency)
);

-- The host's share of one charged trip: gross = fee + net, by the fee policy it was made under.
CREATE TABLE balances.host_earnings
(
    id                  UUID         NOT NULL PRIMARY KEY,
    host_id             UUID         NOT NULL,
    booking_id          UUID         NOT NULL UNIQUE,
    trip_payment_id     UUID         NOT NULL UNIQUE,
    listing_id          UUID,
    car_name            VARCHAR(200),
    trip_start          DATE,
    trip_end            DATE,
    currency            VARCHAR(3)   NOT NULL,
    gross_minor         BIGINT       NOT NULL CHECK (gross_minor > 0),
    fee_minor           BIGINT       NOT NULL CHECK (fee_minor >= 0),
    net_minor           BIGINT       NOT NULL CHECK (net_minor >= 0),
    fee_policy_version  INTEGER      NOT NULL,
    fee_basis_points    INTEGER      NOT NULL CHECK (fee_basis_points BETWEEN 0 AND 10000),
    refunded_gross_minor BIGINT      NOT NULL DEFAULT 0,
    refunded_fee_minor  BIGINT       NOT NULL DEFAULT 0,
    refunded_net_minor  BIGINT       NOT NULL DEFAULT 0,
    status              VARCHAR(20)  NOT NULL CHECK (status IN ('PENDING_TRIP', 'IN_DISPUTE_WINDOW', 'AVAILABLE',
                                                                 'PAID_OUT', 'REVERSED')),
    charged_at          TIMESTAMP(6) NOT NULL,
    settled_at          TIMESTAMP(6),
    release_on          TIMESTAMP(6),
    released_at         TIMESTAMP(6),
    created_at          TIMESTAMP(6) NOT NULL,
    created_by          VARCHAR(100) NOT NULL,
    updated_at          TIMESTAMP(6),
    updated_by          VARCHAR(100),
    deleted             BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at          TIMESTAMP(6),
    version             BIGINT       NOT NULL DEFAULT 0,
    CHECK (gross_minor = fee_minor + net_minor),
    CHECK (refunded_gross_minor = refunded_fee_minor + refunded_net_minor),
    CHECK (refunded_gross_minor BETWEEN 0 AND gross_minor),
    CHECK (refunded_fee_minor BETWEEN 0 AND fee_minor),
    CHECK (refunded_net_minor BETWEEN 0 AND net_minor)
);
CREATE INDEX host_earnings_host_idx ON balances.host_earnings (host_id, charged_at DESC);
-- Earnings the release job looks at.
CREATE INDEX host_earnings_due_idx ON balances.host_earnings (release_on) WHERE status = 'IN_DISPUTE_WINDOW';

CREATE TABLE balances.host_earnings_aud
(
    rev                  BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype              SMALLINT,
    id                   UUID   NOT NULL,
    host_id              UUID,
    booking_id           UUID,
    trip_payment_id      UUID,
    listing_id           UUID,
    car_name             VARCHAR(200),
    trip_start           DATE,
    trip_end             DATE,
    currency             VARCHAR(3),
    gross_minor          BIGINT,
    fee_minor            BIGINT,
    net_minor            BIGINT,
    fee_policy_version   INTEGER,
    fee_basis_points     INTEGER,
    refunded_gross_minor BIGINT,
    refunded_fee_minor   BIGINT,
    refunded_net_minor   BIGINT,
    status               VARCHAR(20),
    charged_at           TIMESTAMP(6),
    settled_at           TIMESTAMP(6),
    release_on           TIMESTAMP(6),
    released_at          TIMESTAMP(6),
    created_at           TIMESTAMP(6),
    created_by           VARCHAR(100),
    updated_at           TIMESTAMP(6),
    updated_by           VARCHAR(100),
    deleted              BOOLEAN,
    deleted_at           TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);
