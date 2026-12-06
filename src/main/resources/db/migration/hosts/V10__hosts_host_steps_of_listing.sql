-- The host steps of listing a first car: profile photo (a public Media image with its permanent URLs), verified
-- mobile number and driver's license. All NULL until the host provides them; activation now needs them too.
ALTER TABLE hosts.host_accounts
    ADD COLUMN profile_photo_id            UUID,
    ADD COLUMN profile_photo_spec_version  INTEGER,
    ADD COLUMN profile_photo_thumbnail_url VARCHAR(1000),
    ADD COLUMN profile_photo_small_url     VARCHAR(1000),
    ADD COLUMN profile_photo_medium_url    VARCHAR(1000),
    ADD COLUMN profile_photo_large_url     VARCHAR(1000),
    ADD COLUMN phone_number          VARCHAR(16),
    ADD COLUMN license_country       VARCHAR(2),
    ADD COLUMN license_number        VARCHAR(30),
    ADD COLUMN license_first_name    VARCHAR(100),
    ADD COLUMN license_last_name     VARCHAR(100),
    ADD COLUMN license_date_of_birth DATE,
    ADD COLUMN license_expires_on    DATE;

ALTER TABLE audit.host_accounts_aud
    ADD COLUMN profile_photo_id            UUID,
    ADD COLUMN profile_photo_spec_version  INTEGER,
    ADD COLUMN profile_photo_thumbnail_url VARCHAR(1000),
    ADD COLUMN profile_photo_small_url     VARCHAR(1000),
    ADD COLUMN profile_photo_medium_url    VARCHAR(1000),
    ADD COLUMN profile_photo_large_url     VARCHAR(1000),
    ADD COLUMN phone_number          VARCHAR(16),
    ADD COLUMN license_country       VARCHAR(2),
    ADD COLUMN license_number        VARCHAR(30),
    ADD COLUMN license_first_name    VARCHAR(100),
    ADD COLUMN license_last_name     VARCHAR(100),
    ADD COLUMN license_date_of_birth DATE,
    ADD COLUMN license_expires_on    DATE;

-- Hosts' copy of the public images hosts uploaded and Media processed (from Media's ImageProcessed): owner and
-- permanent URLs, to take one as a profile photo.
CREATE TABLE hosts.uploaded_images
(
    id            UUID          NOT NULL PRIMARY KEY,
    host_id       UUID          NOT NULL,
    spec_version  INTEGER       NOT NULL,
    thumbnail_url VARCHAR(1000) NOT NULL,
    small_url     VARCHAR(1000) NOT NULL,
    medium_url    VARCHAR(1000) NOT NULL,
    large_url     VARCHAR(1000) NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at TIMESTAMP(6),
    updated_by VARCHAR(100),
    deleted    BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP(6),
    version    BIGINT       NOT NULL DEFAULT 0
);
CREATE INDEX uploaded_images_host_id_idx ON hosts.uploaded_images (host_id);

CREATE TABLE audit.uploaded_images_aud
(
    rev        BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype    SMALLINT,
    id            UUID   NOT NULL,
    host_id       UUID,
    spec_version  INTEGER,
    thumbnail_url VARCHAR(1000),
    small_url     VARCHAR(1000),
    medium_url    VARCHAR(1000),
    large_url     VARCHAR(1000),
    created_at TIMESTAMP(6),
    created_by VARCHAR(100),
    updated_at TIMESTAMP(6),
    updated_by VARCHAR(100),
    deleted    BOOLEAN,
    deleted_at TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);
