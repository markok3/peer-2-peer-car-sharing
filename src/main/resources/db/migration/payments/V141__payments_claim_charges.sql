-- Damage claims v2 (docs/claims/damage-claims-v2-resolution-centre-and-payment.md, section 4): what a renter owes for
-- a damage claim and how they pay it, one row per claim (id = the claim id).

CREATE TABLE payments.claim_charges
(
    id           UUID         NOT NULL PRIMARY KEY,
    renter_id    UUID         NOT NULL,
    host_id      UUID         NOT NULL,
    booking_id   UUID         NOT NULL,
    car_name     VARCHAR(200),
    amount_minor BIGINT       NOT NULL CHECK (amount_minor > 0),
    currency     VARCHAR(3)   NOT NULL,
    status       VARCHAR(20)  NOT NULL CHECK (status IN ('DUE', 'PAYING', 'ACTION_REQUIRED', 'PROCESSING', 'PAID')),
    attempts     INTEGER      NOT NULL DEFAULT 0 CHECK (attempts >= 0),
    card_id      UUID,
    card_brand   VARCHAR(30),
    card_last4   VARCHAR(4),
    intent_ref   VARCHAR(255),
    charge_ref   VARCHAR(255),
    last_failure VARCHAR(300),
    due_since    TIMESTAMP(6) NOT NULL,
    paid_at      TIMESTAMP(6),
    created_at   TIMESTAMP(6) NOT NULL,
    created_by   VARCHAR(100) NOT NULL,
    updated_at   TIMESTAMP(6),
    updated_by   VARCHAR(100),
    deleted      BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at   TIMESTAMP(6),
    version      BIGINT       NOT NULL DEFAULT 0
);

CREATE INDEX claim_charges_renter_idx ON payments.claim_charges (renter_id, due_since DESC);
CREATE UNIQUE INDEX claim_charges_intent_unique ON payments.claim_charges (intent_ref) WHERE intent_ref IS NOT NULL;

CREATE TABLE payments.claim_charges_aud
(
    rev          BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype      SMALLINT,
    id           UUID   NOT NULL,
    renter_id    UUID,
    host_id      UUID,
    booking_id   UUID,
    car_name     VARCHAR(200),
    amount_minor BIGINT,
    currency     VARCHAR(3),
    status       VARCHAR(20),
    attempts     INTEGER,
    card_id      UUID,
    card_brand   VARCHAR(30),
    card_last4   VARCHAR(4),
    intent_ref   VARCHAR(255),
    charge_ref   VARCHAR(255),
    last_failure VARCHAR(300),
    due_since    TIMESTAMP(6),
    paid_at      TIMESTAMP(6),
    created_at   TIMESTAMP(6),
    created_by   VARCHAR(100),
    updated_at   TIMESTAMP(6),
    updated_by   VARCHAR(100),
    deleted      BOOLEAN,
    deleted_at   TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);
