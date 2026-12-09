-- Payments plan v3, slice 2: trip payments. One per hold on a renter's card; charged when the booking is confirmed,
-- released when it is not. Amounts in minor units (cents). Provider objects are opaque references (hold_ref).
CREATE TABLE payments.trip_payments
(
    id             UUID         NOT NULL PRIMARY KEY,
    renter_id      UUID         NOT NULL REFERENCES payments.payment_profiles (id),
    listing_id     UUID         NOT NULL,
    host_id        UUID         NOT NULL,
    start_date     DATE         NOT NULL,
    end_date       DATE         NOT NULL,
    car_name       VARCHAR(200),
    amount_minor   BIGINT       NOT NULL,
    currency       VARCHAR(3)   NOT NULL,
    card_id        UUID         NOT NULL REFERENCES payments.saved_cards (id),
    card_brand     VARCHAR(30)  NOT NULL,
    card_last4     VARCHAR(4)   NOT NULL,
    hold_ref       VARCHAR(255) UNIQUE,
    status         VARCHAR(20)  NOT NULL,
    booking_id     UUID UNIQUE,
    started_at     TIMESTAMP(6) NOT NULL,
    authorized_at  TIMESTAMP(6),
    expires_at     TIMESTAMP(6),
    captured_at    TIMESTAMP(6),
    voided_at      TIMESTAMP(6),
    void_reason    VARCHAR(30),
    failed_at      TIMESTAMP(6),
    failure_reason VARCHAR(300),
    created_at     TIMESTAMP(6) NOT NULL,
    created_by     VARCHAR(100) NOT NULL,
    updated_at     TIMESTAMP(6),
    updated_by     VARCHAR(100),
    deleted        BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at     TIMESTAMP(6),
    version        BIGINT       NOT NULL DEFAULT 0,
    CHECK (amount_minor > 0),
    CHECK (end_date > start_date),
    CHECK (status IN ('AUTHORIZING', 'ACTION_REQUIRED', 'AUTHORIZED', 'CAPTURED', 'VOIDED', 'FAILED'))
);
CREATE INDEX trip_payments_renter_idx ON payments.trip_payments (renter_id, started_at DESC);
-- Unused holds the release job looks at.
CREATE INDEX trip_payments_unlinked_idx ON payments.trip_payments (started_at)
    WHERE booking_id IS NULL AND status IN ('AUTHORIZING', 'ACTION_REQUIRED', 'AUTHORIZED');

-- Trip payments per hour (abuse guard), like card setups.
ALTER TABLE payments.payment_profiles
    ADD COLUMN payment_window_started_at TIMESTAMP(6),
    ADD COLUMN payments_in_window        INTEGER NOT NULL DEFAULT 0 CHECK (payments_in_window >= 0);

ALTER TABLE payments.payment_profiles_aud
    ADD COLUMN payment_window_started_at TIMESTAMP(6),
    ADD COLUMN payments_in_window        INTEGER;

CREATE TABLE payments.trip_payments_aud
(
    rev            BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype        SMALLINT,
    id             UUID   NOT NULL,
    renter_id      UUID,
    listing_id     UUID,
    host_id        UUID,
    start_date     DATE,
    end_date       DATE,
    car_name       VARCHAR(200),
    amount_minor   BIGINT,
    currency       VARCHAR(3),
    card_id        UUID,
    card_brand     VARCHAR(30),
    card_last4     VARCHAR(4),
    hold_ref       VARCHAR(255),
    status         VARCHAR(20),
    booking_id     UUID,
    started_at     TIMESTAMP(6),
    authorized_at  TIMESTAMP(6),
    expires_at     TIMESTAMP(6),
    captured_at    TIMESTAMP(6),
    voided_at      TIMESTAMP(6),
    void_reason    VARCHAR(30),
    failed_at      TIMESTAMP(6),
    failure_reason VARCHAR(300),
    created_at     TIMESTAMP(6),
    created_by     VARCHAR(100),
    updated_at     TIMESTAMP(6),
    updated_by     VARCHAR(100),
    deleted        BOOLEAN,
    deleted_at     TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);
