-- Host profile photos everywhere: Messaging's copy of participants' profile photos (thumbnail URL), one per account,
-- from Hosts' HostPublicProfileChanged (renters have no photos yet). Host profile photo migrations use V70-V79.
CREATE TABLE messaging.participant_photos
(
    id            UUID          NOT NULL PRIMARY KEY,
    role          VARCHAR(20)   NOT NULL,
    thumbnail_url VARCHAR(1000),
    changed_at    TIMESTAMP(6)  NOT NULL,
    created_at    TIMESTAMP(6)  NOT NULL,
    created_by    VARCHAR(100)  NOT NULL,
    updated_at    TIMESTAMP(6),
    updated_by    VARCHAR(100),
    deleted       BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at    TIMESTAMP(6),
    version       BIGINT        NOT NULL DEFAULT 0
);

CREATE TABLE messaging.participant_photos_aud
(
    rev           BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype       SMALLINT,
    id            UUID   NOT NULL,
    role          VARCHAR(20),
    thumbnail_url VARCHAR(1000),
    changed_at    TIMESTAMP(6),
    created_at    TIMESTAMP(6),
    created_by    VARCHAR(100),
    updated_at    TIMESTAMP(6),
    updated_by    VARCHAR(100),
    deleted       BOOLEAN,
    deleted_at    TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);
