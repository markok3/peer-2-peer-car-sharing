-- Renter and host accounts are separate aggregates with separate tables.

CREATE TABLE accounts.renter_accounts
(
    id                 UUID         NOT NULL PRIMARY KEY,
    first_name         VARCHAR(100) NOT NULL,
    last_name          VARCHAR(100) NOT NULL,
    email              VARCHAR(254) NOT NULL,
    license_number     VARCHAR(50),
    license_issued_on  DATE,
    license_expires_on DATE,
    license_verified   BOOLEAN      NOT NULL DEFAULT FALSE,
    status             VARCHAR(20)  NOT NULL,
    -- auditing, soft delete, optimistic locking (BaseEntity)
    created_at         TIMESTAMP(6) NOT NULL,
    created_by         VARCHAR(100) NOT NULL,
    updated_at         TIMESTAMP(6),
    updated_by         VARCHAR(100),
    deleted            BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at         TIMESTAMP(6),
    version            BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT renter_accounts_email_key UNIQUE (email)
);

CREATE TABLE accounts.host_accounts
(
    id         UUID         NOT NULL PRIMARY KEY,
    first_name VARCHAR(100) NOT NULL,
    last_name  VARCHAR(100) NOT NULL,
    email      VARCHAR(254) NOT NULL,
    status     VARCHAR(20)  NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at TIMESTAMP(6),
    updated_by VARCHAR(100),
    deleted    BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP(6),
    version    BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT host_accounts_email_key UNIQUE (email)
);

CREATE TABLE audit.renter_accounts_aud
(
    rev                BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype            SMALLINT,
    id                 UUID   NOT NULL,
    first_name         VARCHAR(100),
    last_name          VARCHAR(100),
    email              VARCHAR(254),
    license_number     VARCHAR(50),
    license_issued_on  DATE,
    license_expires_on DATE,
    license_verified   BOOLEAN,
    status             VARCHAR(20),
    created_at         TIMESTAMP(6),
    created_by         VARCHAR(100),
    updated_at         TIMESTAMP(6),
    updated_by         VARCHAR(100),
    deleted            BOOLEAN,
    deleted_at         TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

CREATE TABLE audit.host_accounts_aud
(
    rev        BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype    SMALLINT,
    id         UUID   NOT NULL,
    first_name VARCHAR(100),
    last_name  VARCHAR(100),
    email      VARCHAR(254),
    status     VARCHAR(20),
    created_at TIMESTAMP(6),
    created_by VARCHAR(100),
    updated_at TIMESTAMP(6),
    updated_by VARCHAR(100),
    deleted    BOOLEAN,
    deleted_at TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);
