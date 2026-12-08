-- Security deposit v1 (docs/payments/security-deposit-v1-plan.md): a trip's security deposit, one row per booking
-- (id = the booking id): the hold on the renter's card and its renewals, the damage claim it is kept for, the money
-- taken from it and what went back. done = nothing left to look after (the job skips it).

CREATE TABLE payments.security_deposits
(
    id                     UUID         NOT NULL PRIMARY KEY,
    renter_id              UUID         NOT NULL,
    host_id                UUID         NOT NULL,
    car_name               VARCHAR(200),
    amount_minor           BIGINT       NOT NULL CHECK (amount_minor > 0),
    currency               VARCHAR(3)   NOT NULL,
    pick_up_date           DATE         NOT NULL,
    status                 VARCHAR(20)  NOT NULL CHECK (status IN ('AWAITING_HOLD', 'ACTION_REQUIRED', 'HELD',
                                                                   'CAPTURING', 'CHARGED', 'APPLIED', 'RELEASED',
                                                                   'LAPSED', 'CANCELLED')),
    renewal_allowed        BOOLEAN      NOT NULL DEFAULT FALSE,
    card_id                UUID,
    card_brand             VARCHAR(30),
    card_last4             VARCHAR(4),
    attempts               INTEGER      NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    attempt_in_flight      BOOLEAN      NOT NULL DEFAULT FALSE,
    last_attempt_automatic BOOLEAN      NOT NULL DEFAULT FALSE,
    attempt_ref            VARCHAR(255),
    hold_ref               VARCHAR(255),
    hold_expires_at        TIMESTAMP(6),
    held_at                TIMESTAMP(6),
    renewal_failed_at      TIMESTAMP(6),
    release_pending_ref    VARCHAR(255),
    last_failure           VARCHAR(300),
    trip_ended_at          TIMESTAMP(6),
    release_at             TIMESTAMP(6),
    claim_id               UUID,
    claimed_minor          BIGINT       NOT NULL DEFAULT 0,
    claim_owed_minor       BIGINT,
    capture_minor          BIGINT       NOT NULL DEFAULT 0,
    charge_ref             VARCHAR(255),
    captured_minor         BIGINT       NOT NULL DEFAULT 0 CHECK (captured_minor >= 0),
    applied_minor          BIGINT       NOT NULL DEFAULT 0 CHECK (applied_minor >= 0),
    refund_due_minor       BIGINT       NOT NULL DEFAULT 0 CHECK (refund_due_minor >= 0),
    refund_ref             VARCHAR(255),
    refund_status          VARCHAR(20),
    refunded_minor         BIGINT       NOT NULL DEFAULT 0 CHECK (refunded_minor >= 0),
    closed_at              TIMESTAMP(6),
    done                   BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at             TIMESTAMP(6) NOT NULL,
    created_by             VARCHAR(100) NOT NULL,
    updated_at             TIMESTAMP(6),
    updated_by             VARCHAR(100),
    deleted                BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at             TIMESTAMP(6),
    version                BIGINT       NOT NULL DEFAULT 0,
    CHECK (applied_minor + refund_due_minor <= captured_minor)
);

CREATE INDEX security_deposits_open_idx ON payments.security_deposits (id) WHERE done = FALSE AND deleted = FALSE;
CREATE INDEX security_deposits_claim_idx ON payments.security_deposits (claim_id) WHERE claim_id IS NOT NULL;
CREATE UNIQUE INDEX security_deposits_hold_unique ON payments.security_deposits (hold_ref) WHERE hold_ref IS NOT NULL;
CREATE UNIQUE INDEX security_deposits_attempt_unique ON payments.security_deposits (attempt_ref)
    WHERE attempt_ref IS NOT NULL;
CREATE UNIQUE INDEX security_deposits_refund_unique ON payments.security_deposits (refund_ref)
    WHERE refund_ref IS NOT NULL;

CREATE TABLE payments.security_deposits_aud
(
    rev                    BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype                SMALLINT,
    id                     UUID   NOT NULL,
    renter_id              UUID,
    host_id                UUID,
    car_name               VARCHAR(200),
    amount_minor           BIGINT,
    currency               VARCHAR(3),
    pick_up_date           DATE,
    status                 VARCHAR(20),
    renewal_allowed        BOOLEAN,
    card_id                UUID,
    card_brand             VARCHAR(30),
    card_last4             VARCHAR(4),
    attempts               INTEGER,
    attempt_in_flight      BOOLEAN,
    last_attempt_automatic BOOLEAN,
    attempt_ref            VARCHAR(255),
    hold_ref               VARCHAR(255),
    hold_expires_at        TIMESTAMP(6),
    held_at                TIMESTAMP(6),
    renewal_failed_at      TIMESTAMP(6),
    release_pending_ref    VARCHAR(255),
    last_failure           VARCHAR(300),
    trip_ended_at          TIMESTAMP(6),
    release_at             TIMESTAMP(6),
    claim_id               UUID,
    claimed_minor          BIGINT,
    claim_owed_minor       BIGINT,
    capture_minor          BIGINT,
    charge_ref             VARCHAR(255),
    captured_minor         BIGINT,
    applied_minor          BIGINT,
    refund_due_minor       BIGINT,
    refund_ref             VARCHAR(255),
    refund_status          VARCHAR(20),
    refunded_minor         BIGINT,
    closed_at              TIMESTAMP(6),
    done                   BOOLEAN,
    created_at             TIMESTAMP(6),
    created_by             VARCHAR(100),
    updated_at             TIMESTAMP(6),
    updated_by             VARCHAR(100),
    deleted                BOOLEAN,
    deleted_at             TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

-- What the trip's security deposit paid of a damage claim; the renter pays only the rest.
ALTER TABLE payments.claim_charges
    ADD COLUMN deposit_minor BIGINT NOT NULL DEFAULT 0 CHECK (deposit_minor >= 0 AND deposit_minor <= amount_minor);

ALTER TABLE payments.claim_charges_aud
    ADD COLUMN deposit_minor BIGINT;
