-- Host profile photos everywhere: Listing's copy of what renters may see of a host on the car page (first name and
-- profile photo thumbnail), from Hosts' HostPublicProfileChanged. Host profile photo migrations use V70-V79.
CREATE TABLE listing.host_profiles
(
    id                  UUID          NOT NULL PRIMARY KEY,
    first_name          VARCHAR(100)  NOT NULL,
    photo_thumbnail_url VARCHAR(1000),
    changed_at          TIMESTAMP(6)  NOT NULL,
    created_at          TIMESTAMP(6)  NOT NULL,
    created_by          VARCHAR(100)  NOT NULL,
    updated_at          TIMESTAMP(6),
    updated_by          VARCHAR(100),
    deleted             BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at          TIMESTAMP(6),
    version             BIGINT        NOT NULL DEFAULT 0
);

CREATE TABLE listing.host_profiles_aud
(
    rev                 BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype             SMALLINT,
    id                  UUID   NOT NULL,
    first_name          VARCHAR(100),
    photo_thumbnail_url VARCHAR(1000),
    changed_at          TIMESTAMP(6),
    created_at          TIMESTAMP(6),
    created_by          VARCHAR(100),
    updated_at          TIMESTAMP(6),
    updated_by          VARCHAR(100),
    deleted             BOOLEAN,
    deleted_at          TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);
