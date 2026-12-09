-- Payments plan v3, slice 6: a renter's bank disputing a charged trip payment (a chargeback, or an inquiry before
-- one). Created and changed only from what the payment provider says; a closed dispute never reopens.
CREATE TABLE payments.disputes
(
    id              UUID         NOT NULL PRIMARY KEY,
    trip_payment_id UUID         NOT NULL REFERENCES payments.trip_payments (id),
    gateway_ref     VARCHAR(255) NOT NULL UNIQUE,
    amount_minor    BIGINT       NOT NULL CHECK (amount_minor > 0),
    reason          VARCHAR(60),
    status          VARCHAR(10)  NOT NULL CHECK (status IN ('OPEN', 'WON', 'LOST')),
    opened_at       TIMESTAMP(6) NOT NULL,
    respond_by      TIMESTAMP(6),
    closed_at       TIMESTAMP(6),
    created_at      TIMESTAMP(6) NOT NULL,
    created_by      VARCHAR(100) NOT NULL,
    updated_at      TIMESTAMP(6),
    updated_by      VARCHAR(100),
    deleted         BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at      TIMESTAMP(6),
    version         BIGINT       NOT NULL DEFAULT 0,
    CHECK ((status = 'OPEN') = (closed_at IS NULL))
);
CREATE INDEX disputes_trip_payment_idx ON payments.disputes (trip_payment_id);
CREATE INDEX disputes_open_idx ON payments.disputes (opened_at) WHERE status = 'OPEN';

CREATE TABLE payments.disputes_aud
(
    rev             BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype         SMALLINT,
    id              UUID   NOT NULL,
    trip_payment_id UUID,
    gateway_ref     VARCHAR(255),
    amount_minor    BIGINT,
    reason          VARCHAR(60),
    status          VARCHAR(10),
    opened_at       TIMESTAMP(6),
    respond_by      TIMESTAMP(6),
    closed_at       TIMESTAMP(6),
    created_at      TIMESTAMP(6),
    created_by      VARCHAR(100),
    updated_at      TIMESTAMP(6),
    updated_by      VARCHAR(100),
    deleted         BOOLEAN,
    deleted_at      TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

-- Charges are looked up by reference when a dispute arrives.
CREATE INDEX IF NOT EXISTS trip_payments_charge_idx ON payments.trip_payments (charge_ref);
