-- Payments module, slice 1 (docs/payments/payments-v3-plan-stripe-checked.md): renters' saved cards and the provider
-- webhook events already handled. No card numbers, security codes or other card data beyond brand, last 4, expiry
-- and the provider's fingerprint are ever stored. Provider objects are opaque references (gateway_ref, payer_ref).
CREATE SCHEMA IF NOT EXISTS payments;

-- One per renter (id = the renter's id), opened with their first card setup.
CREATE TABLE payments.payment_profiles
(
    id                       UUID         NOT NULL PRIMARY KEY,
    payer_ref                VARCHAR(255) NOT NULL UNIQUE,
    setup_window_started_at  TIMESTAMP(6),
    setups_in_window         INTEGER      NOT NULL DEFAULT 0,
    created_at               TIMESTAMP(6) NOT NULL,
    created_by               VARCHAR(100) NOT NULL,
    updated_at               TIMESTAMP(6),
    updated_by               VARCHAR(100),
    deleted                  BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at               TIMESTAMP(6),
    version                  BIGINT       NOT NULL DEFAULT 0,
    CHECK (setups_in_window >= 0)
);

-- Cards are never deleted: removed ones keep their row with removed_at.
CREATE TABLE payments.saved_cards
(
    id           UUID         NOT NULL PRIMARY KEY,
    renter_id    UUID         NOT NULL REFERENCES payments.payment_profiles (id),
    gateway_ref  VARCHAR(255) NOT NULL UNIQUE,
    brand        VARCHAR(30)  NOT NULL,
    last4        VARCHAR(4)   NOT NULL,
    exp_month    INTEGER      NOT NULL,
    exp_year     INTEGER      NOT NULL,
    fingerprint  VARCHAR(100) NOT NULL,
    holder_name  VARCHAR(100),
    default_card BOOLEAN      NOT NULL DEFAULT FALSE,
    added_at     TIMESTAMP(6) NOT NULL,
    removed_at   TIMESTAMP(6),
    created_at   TIMESTAMP(6) NOT NULL,
    created_by   VARCHAR(100) NOT NULL,
    updated_at   TIMESTAMP(6),
    updated_by   VARCHAR(100),
    deleted      BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at   TIMESTAMP(6),
    version      BIGINT       NOT NULL DEFAULT 0,
    CHECK (exp_month BETWEEN 1 AND 12),
    CHECK (last4 ~ '^[0-9]{4}$')
);
CREATE INDEX saved_cards_renter_idx ON payments.saved_cards (renter_id);
-- The same card is saved once per renter while it is not removed.
CREATE UNIQUE INDEX saved_cards_active_fingerprint_uq ON payments.saved_cards (renter_id, fingerprint)
    WHERE removed_at IS NULL AND deleted = FALSE;
-- At most one default card per renter, checked at commit (moving the default changes two rows in one transaction).
ALTER TABLE payments.saved_cards
    ADD CONSTRAINT saved_cards_one_default EXCLUDE USING btree (renter_id WITH =)
        WHERE (default_card AND removed_at IS NULL AND deleted = FALSE) DEFERRABLE INITIALLY DEFERRED;

-- Provider webhook events already applied (the provider delivers events more than once).
CREATE TABLE payments.processed_gateway_events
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

-- Change history (Envers), in the module's own schema.
CREATE TABLE payments.payment_profiles_aud
(
    rev                      BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype                  SMALLINT,
    id                       UUID   NOT NULL,
    payer_ref                VARCHAR(255),
    setup_window_started_at  TIMESTAMP(6),
    setups_in_window         INTEGER,
    created_at               TIMESTAMP(6),
    created_by               VARCHAR(100),
    updated_at               TIMESTAMP(6),
    updated_by               VARCHAR(100),
    deleted                  BOOLEAN,
    deleted_at               TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

CREATE TABLE payments.saved_cards_aud
(
    rev          BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype      SMALLINT,
    id           UUID   NOT NULL,
    renter_id    UUID,
    gateway_ref  VARCHAR(255),
    brand        VARCHAR(30),
    last4        VARCHAR(4),
    exp_month    INTEGER,
    exp_year     INTEGER,
    fingerprint  VARCHAR(100),
    holder_name  VARCHAR(100),
    default_card BOOLEAN,
    added_at     TIMESTAMP(6),
    removed_at   TIMESTAMP(6),
    created_at   TIMESTAMP(6),
    created_by   VARCHAR(100),
    updated_at   TIMESTAMP(6),
    updated_by   VARCHAR(100),
    deleted      BOOLEAN,
    deleted_at   TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

CREATE TABLE payments.processed_gateway_events_aud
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
