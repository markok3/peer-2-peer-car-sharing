-- Media module: one row per uploaded image. The files live in object storage (S3); this table says where, which
-- variants exist and how far the image got. Other modules keep only the image id, never a foreign key.
CREATE SCHEMA IF NOT EXISTS media;

CREATE TABLE media.images
(
    id                  UUID         NOT NULL PRIMARY KEY,
    uploader_kind       VARCHAR(10)  NOT NULL,
    uploader_id         UUID         NOT NULL,
    access              VARCHAR(10)  NOT NULL,
    status              VARCHAR(20)  NOT NULL,
    declared_format     VARCHAR(10)  NOT NULL,
    declared_size_bytes BIGINT       NOT NULL CHECK (declared_size_bytes > 0),
    upload_key          VARCHAR(200) NOT NULL,
    detected_format     VARCHAR(10),
    width               INTEGER,
    height              INTEGER,
    master_key          VARCHAR(200),
    variants            JSONB        NOT NULL DEFAULT '[]',
    spec_version        INTEGER      NOT NULL DEFAULT 0,
    rejection_reason    VARCHAR(500),
    created_at          TIMESTAMP(6) NOT NULL,
    created_by          VARCHAR(100) NOT NULL,
    updated_at          TIMESTAMP(6),
    updated_by          VARCHAR(100),
    deleted             BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at          TIMESTAMP(6),
    version             BIGINT       NOT NULL DEFAULT 0
);
CREATE INDEX images_uploader_idx ON media.images (uploader_kind, uploader_id);
-- Reprocessing looks for ready images made with an older variant specification.
CREATE INDEX images_status_spec_idx ON media.images (status, spec_version);

CREATE TABLE audit.images_aud
(
    rev                 BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype             SMALLINT,
    id                  UUID   NOT NULL,
    uploader_kind       VARCHAR(10),
    uploader_id         UUID,
    access              VARCHAR(10),
    status              VARCHAR(20),
    declared_format     VARCHAR(10),
    declared_size_bytes BIGINT,
    upload_key          VARCHAR(200),
    detected_format     VARCHAR(10),
    width               INTEGER,
    height              INTEGER,
    master_key          VARCHAR(200),
    variants            JSONB,
    spec_version        INTEGER,
    rejection_reason    VARCHAR(500),
    created_at          TIMESTAMP(6),
    created_by          VARCHAR(100),
    updated_at          TIMESTAMP(6),
    updated_by          VARCHAR(100),
    deleted             BOOLEAN,
    deleted_at          TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);
