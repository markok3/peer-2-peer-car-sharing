-- Payments plan v3, slice 3: refunds of charged trip payments (a cancelled booking). A trip payment keeps the refund
-- policy version it was made under and how much was paid back; never more than charged.
ALTER TABLE payments.trip_payments
    DROP CONSTRAINT trip_payments_status_check,
    ADD CONSTRAINT trip_payments_status_check CHECK (status IN ('AUTHORIZING', 'ACTION_REQUIRED', 'AUTHORIZED',
        'CAPTURED', 'PARTLY_REFUNDED', 'REFUNDED', 'VOIDED', 'FAILED')),
    ADD COLUMN refund_policy_version INTEGER NOT NULL DEFAULT 1,
    ADD COLUMN refunded_minor        BIGINT  NOT NULL DEFAULT 0,
    ADD CONSTRAINT trip_payments_refunded_check CHECK (refunded_minor >= 0 AND refunded_minor <= amount_minor);

ALTER TABLE payments.trip_payments_aud
    ADD COLUMN refund_policy_version INTEGER,
    ADD COLUMN refunded_minor        BIGINT;

CREATE TABLE payments.refunds
(
    id              UUID         NOT NULL PRIMARY KEY,
    trip_payment_id UUID         NOT NULL REFERENCES payments.trip_payments (id),
    amount_minor    BIGINT       NOT NULL CHECK (amount_minor > 0),
    reason          VARCHAR(30)  NOT NULL,
    status          VARCHAR(20)  NOT NULL CHECK (status IN ('PENDING', 'SUCCEEDED', 'FAILED')),
    gateway_ref     VARCHAR(255) UNIQUE,
    requested_at    TIMESTAMP(6) NOT NULL,
    completed_at    TIMESTAMP(6),
    failure_reason  VARCHAR(300),
    created_at      TIMESTAMP(6) NOT NULL,
    created_by      VARCHAR(100) NOT NULL,
    updated_at      TIMESTAMP(6),
    updated_by      VARCHAR(100),
    deleted         BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at      TIMESTAMP(6),
    version         BIGINT       NOT NULL DEFAULT 0
);
CREATE INDEX refunds_trip_payment_idx ON payments.refunds (trip_payment_id);
CREATE INDEX refunds_pending_idx ON payments.refunds (requested_at) WHERE status = 'PENDING';
-- A cancelled booking is refunded once.
CREATE UNIQUE INDEX refunds_one_cancellation_uq ON payments.refunds (trip_payment_id)
    WHERE reason = 'BOOKING_CANCELLED' AND deleted = FALSE;

CREATE TABLE payments.refunds_aud
(
    rev             BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype         SMALLINT,
    id              UUID   NOT NULL,
    trip_payment_id UUID,
    amount_minor    BIGINT,
    reason          VARCHAR(30),
    status          VARCHAR(20),
    gateway_ref     VARCHAR(255),
    requested_at    TIMESTAMP(6),
    completed_at    TIMESTAMP(6),
    failure_reason  VARCHAR(300),
    created_at      TIMESTAMP(6),
    created_by      VARCHAR(100),
    updated_at      TIMESTAMP(6),
    updated_by      VARCHAR(100),
    deleted         BOOLEAN,
    deleted_at      TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);
