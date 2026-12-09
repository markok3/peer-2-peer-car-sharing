-- Damage claims (support v6, slice 3: docs/support/support-system-v6-plan-staff-actions-claims-audit.md, section 6).
-- A host claims repair costs for damage found after a trip; the renter accepts or disputes; staff decide disputed
-- claims. Own schema; booking_id, listing_id, host_id and renter_id are ids from other modules, never foreign keys.
-- Nothing is deleted: a withdrawn or decided claim keeps its row and its timeline.
CREATE SCHEMA IF NOT EXISTS claims;

CREATE TABLE claims.damage_claims
(
    id                       UUID          NOT NULL PRIMARY KEY,
    booking_id               UUID          NOT NULL,
    listing_id               UUID          NOT NULL,
    host_id                  UUID          NOT NULL,
    renter_id                UUID          NOT NULL,
    car_name                 VARCHAR(200),
    host_name                VARCHAR(200)  NOT NULL,
    renter_name              VARCHAR(200)  NOT NULL,
    trip_start_date          DATE          NOT NULL,
    trip_end_date            DATE          NOT NULL,
    status                   VARCHAR(20)   NOT NULL,
    items                    JSONB         NOT NULL,
    damages                  JSONB         NOT NULL,
    claimed_amount           NUMERIC(12, 2) NOT NULL,
    claimed_currency         VARCHAR(3)    NOT NULL,
    filed_at                 TIMESTAMP(6)  NOT NULL,
    answer_due_at            TIMESTAMP(6)  NOT NULL,
    answer                   VARCHAR(20),
    answer_comment           VARCHAR(2000),
    answered_at              TIMESTAMP(6),
    in_review_since          TIMESTAMP(6),
    decision_outcome         VARCHAR(20),
    decision_approved_amount NUMERIC(12, 2),
    decision_approved_currency VARCHAR(3),
    decision_reason          VARCHAR(40),
    decision_note            VARCHAR(2000),
    decision_decided_by      UUID,
    decision_decided_by_name VARCHAR(200),
    decision_decided_at      TIMESTAMP(6),
    withdrawn_at             TIMESTAMP(6),
    last_activity_at         TIMESTAMP(6)  NOT NULL,
    entry_count              INTEGER       NOT NULL DEFAULT 0,
    created_at               TIMESTAMP(6)  NOT NULL,
    created_by               VARCHAR(100)  NOT NULL,
    updated_at               TIMESTAMP(6),
    updated_by               VARCHAR(100),
    deleted                  BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at               TIMESTAMP(6),
    version                  BIGINT        NOT NULL DEFAULT 0
);
-- One claim per trip.
CREATE UNIQUE INDEX damage_claims_booking_uq ON claims.damage_claims (booking_id);
CREATE INDEX damage_claims_host_idx ON claims.damage_claims (host_id, filed_at DESC);
CREATE INDEX damage_claims_renter_idx ON claims.damage_claims (renter_id, filed_at DESC);
CREATE INDEX damage_claims_listing_idx ON claims.damage_claims (listing_id, filed_at DESC);
CREATE INDEX damage_claims_status_idx ON claims.damage_claims (status, answer_due_at);

CREATE TABLE claims.damage_claims_aud
(
    rev                      BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype                  SMALLINT,
    id                       UUID   NOT NULL,
    booking_id               UUID,
    listing_id               UUID,
    host_id                  UUID,
    renter_id                UUID,
    car_name                 VARCHAR(200),
    host_name                VARCHAR(200),
    renter_name              VARCHAR(200),
    trip_start_date          DATE,
    trip_end_date            DATE,
    status                   VARCHAR(20),
    items                    JSONB,
    damages                  JSONB,
    claimed_amount           NUMERIC(12, 2),
    claimed_currency         VARCHAR(3),
    filed_at                 TIMESTAMP(6),
    answer_due_at            TIMESTAMP(6),
    answer                   VARCHAR(20),
    answer_comment           VARCHAR(2000),
    answered_at              TIMESTAMP(6),
    in_review_since          TIMESTAMP(6),
    decision_outcome         VARCHAR(20),
    decision_approved_amount NUMERIC(12, 2),
    decision_approved_currency VARCHAR(3),
    decision_reason          VARCHAR(40),
    decision_note            VARCHAR(2000),
    decision_decided_by      UUID,
    decision_decided_by_name VARCHAR(200),
    decision_decided_at      TIMESTAMP(6),
    withdrawn_at             TIMESTAMP(6),
    last_activity_at         TIMESTAMP(6),
    entry_count              INTEGER,
    created_at               TIMESTAMP(6),
    created_by               VARCHAR(100),
    updated_at               TIMESTAMP(6),
    updated_by               VARCHAR(100),
    deleted                  BOOLEAN,
    deleted_at               TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

-- The claim's timeline: who said or did what, numbered per claim. Staff notes (internal) are never shown to the
-- host or the renter. Entries only ever grow.
CREATE TABLE claims.claim_entries
(
    id          UUID          NOT NULL PRIMARY KEY,
    claim_id    UUID          NOT NULL REFERENCES claims.damage_claims (id),
    sequence    INTEGER       NOT NULL,
    author      VARCHAR(20)   NOT NULL,
    author_id   UUID,
    author_name VARCHAR(200),
    kind        VARCHAR(20)   NOT NULL,
    text        VARCHAR(2000),
    internal    BOOLEAN       NOT NULL,
    posted_at   TIMESTAMP(6)  NOT NULL,
    created_at  TIMESTAMP(6)  NOT NULL,
    created_by  VARCHAR(100)  NOT NULL,
    updated_at  TIMESTAMP(6),
    updated_by  VARCHAR(100),
    deleted     BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at  TIMESTAMP(6),
    version     BIGINT        NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX claim_entries_sequence_uq ON claims.claim_entries (claim_id, sequence);

CREATE TABLE claims.claim_entries_aud
(
    rev         BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype     SMALLINT,
    id          UUID   NOT NULL,
    claim_id    UUID,
    sequence    INTEGER,
    author      VARCHAR(20),
    author_id   UUID,
    author_name VARCHAR(200),
    kind        VARCHAR(20),
    text        VARCHAR(2000),
    internal    BOOLEAN,
    posted_at   TIMESTAMP(6),
    created_at  TIMESTAMP(6),
    created_by  VARCHAR(100),
    updated_at  TIMESTAMP(6),
    updated_by  VARCHAR(100),
    deleted     BOOLEAN,
    deleted_at  TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

-- Local copy of Media's answers about public images (processed or rejected): who uploaded each and its permanent
-- URLs, so a claim shows its photos without asking Media and a host attaches only their own images.
CREATE TABLE claims.claim_photos
(
    id            UUID          NOT NULL PRIMARY KEY,
    uploader_kind VARCHAR(10)   NOT NULL,
    uploader_id   UUID          NOT NULL,
    status        VARCHAR(20)   NOT NULL,
    spec_version  INTEGER       NOT NULL,
    thumbnail_url VARCHAR(1000),
    small_url     VARCHAR(1000),
    medium_url    VARCHAR(1000),
    large_url     VARCHAR(1000),
    created_at    TIMESTAMP(6)  NOT NULL,
    created_by    VARCHAR(100)  NOT NULL,
    updated_at    TIMESTAMP(6),
    updated_by    VARCHAR(100),
    deleted       BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at    TIMESTAMP(6),
    version       BIGINT        NOT NULL DEFAULT 0
);

CREATE TABLE claims.claim_photos_aud
(
    rev           BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype       SMALLINT,
    id            UUID   NOT NULL,
    uploader_kind VARCHAR(10),
    uploader_id   UUID,
    status        VARCHAR(20),
    spec_version  INTEGER,
    thumbnail_url VARCHAR(1000),
    small_url     VARCHAR(1000),
    medium_url    VARCHAR(1000),
    large_url     VARCHAR(1000),
    created_at    TIMESTAMP(6),
    created_by    VARCHAR(100),
    updated_at    TIMESTAMP(6),
    updated_by    VARCHAR(100),
    deleted       BOOLEAN,
    deleted_at    TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);
