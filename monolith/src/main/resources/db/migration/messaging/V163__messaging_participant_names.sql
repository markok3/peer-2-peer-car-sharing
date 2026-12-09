-- Migration step 0b (docs/architecture/migration-step-0b-contact-copies-v1.md): this module's own copy of renters' and
-- hosts' names, from RenterContactDetailsChanged and HostContactDetailsChanged, instead of asking Renters and Hosts.
-- One row per account; id = name-based UUID of "<role>:<account id>".
CREATE TABLE messaging.participant_names
(
    id         UUID         NOT NULL PRIMARY KEY,
    role       VARCHAR(20)  NOT NULL,
    account_id UUID         NOT NULL,
    first_name VARCHAR(100),
    last_name  VARCHAR(100),
    changed_at TIMESTAMP(6) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at TIMESTAMP(6),
    updated_by VARCHAR(100),
    deleted    BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP(6),
    version    BIGINT       NOT NULL DEFAULT 0
);

CREATE TABLE messaging.participant_names_aud
(
    rev        BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype    SMALLINT,
    id         UUID   NOT NULL,
    role       VARCHAR(20),
    account_id UUID,
    first_name VARCHAR(100),
    last_name  VARCHAR(100),
    changed_at TIMESTAMP(6),
    created_at TIMESTAMP(6),
    created_by VARCHAR(100),
    updated_at TIMESTAMP(6),
    updated_by VARCHAR(100),
    deleted    BOOLEAN,
    deleted_at TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);
