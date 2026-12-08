-- Context map decisions v1: Balances keeps each host's email (what the payout provider writes to) from Hosts' events
-- (HostRegistered, HostEmailChanged) instead of asking Hosts (hosts.HostContacts). Hosts stays upstream.
CREATE TABLE balances.payout_hosts
(
    host_id     UUID         NOT NULL PRIMARY KEY,
    email       VARCHAR(254) NOT NULL,
    email_as_of TIMESTAMP(6) NOT NULL,
    created_at  TIMESTAMP(6) NOT NULL,
    created_by  VARCHAR(100) NOT NULL,
    updated_at  TIMESTAMP(6),
    updated_by  VARCHAR(100),
    deleted     BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at  TIMESTAMP(6),
    version     BIGINT       NOT NULL DEFAULT 0
);

CREATE TABLE balances.payout_hosts_aud
(
    rev         BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype     SMALLINT,
    host_id     UUID   NOT NULL,
    email       VARCHAR(254),
    email_as_of TIMESTAMP(6),
    created_at  TIMESTAMP(6),
    created_by  VARCHAR(100),
    updated_at  TIMESTAMP(6),
    updated_by  VARCHAR(100),
    deleted     BOOLEAN,
    deleted_at  TIMESTAMP(6),
    PRIMARY KEY (rev, host_id)
);

-- One-time fill for hosts registered before this version. The only read of another module's schema, done once at
-- the moment the copy is introduced (like V7 and V160); from now on only Hosts' events change this table.
INSERT INTO balances.payout_hosts (host_id, email, email_as_of, created_at, created_by)
SELECT h.id, h.email, COALESCE(h.updated_at, h.created_at), now(), 'SYSTEM'
FROM hosts.host_accounts h
WHERE h.deleted = false;
