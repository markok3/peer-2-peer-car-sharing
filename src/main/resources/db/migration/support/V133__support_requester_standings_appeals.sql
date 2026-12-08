-- Support v6 (docs/support/support-system-v6-plan-staff-actions-claims-audit.md, slice 1): Support's copy of each
-- account's standing (suspended, terminated or closed; who decided; until when it may appeal), the staff member who
-- restricted the requester of a case (never handles the appeal), and terminated accounts on cases. Appeals are the new
-- topic APPEAL (topic has no check constraint).

ALTER TABLE support.cases
    ADD COLUMN restricted_by UUID;

ALTER TABLE support.cases_aud
    ADD COLUMN restricted_by UUID;

ALTER TABLE support.cases
    DROP CONSTRAINT cases_requester_account_state_check,
    ADD CONSTRAINT cases_requester_account_state_check
        CHECK (requester_account_state IN ('SUSPENDED', 'TERMINATED', 'CLOSED'));

CREATE TABLE support.requester_standings
(
    id             UUID         NOT NULL PRIMARY KEY,
    requester_kind VARCHAR(10)  NOT NULL,
    account_id     UUID         NOT NULL,
    state          VARCHAR(20),
    restricted_by  UUID,
    appeal_until   TIMESTAMP(6),
    changed_at     TIMESTAMP(6),
    created_at     TIMESTAMP(6) NOT NULL,
    created_by     VARCHAR(100) NOT NULL,
    updated_at     TIMESTAMP(6),
    updated_by     VARCHAR(100),
    deleted        BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at     TIMESTAMP(6),
    version        BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT requester_standings_kind_check CHECK (requester_kind IN ('RENTER', 'HOST')),
    CONSTRAINT requester_standings_state_check CHECK (state IN ('SUSPENDED', 'TERMINATED', 'CLOSED')),
    CONSTRAINT requester_standings_account_unique UNIQUE (requester_kind, account_id)
);

CREATE TABLE support.requester_standings_aud
(
    rev            BIGINT       NOT NULL REFERENCES audit.revisions (id),
    revtype        SMALLINT,
    id             UUID         NOT NULL,
    requester_kind VARCHAR(10),
    account_id     UUID,
    state          VARCHAR(20),
    restricted_by  UUID,
    appeal_until   TIMESTAMP(6),
    changed_at     TIMESTAMP(6),
    created_at     TIMESTAMP(6),
    created_by     VARCHAR(100),
    updated_at     TIMESTAMP(6),
    updated_by     VARCHAR(100),
    deleted        BOOLEAN,
    deleted_at     TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);
