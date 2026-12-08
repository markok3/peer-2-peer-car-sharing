-- Support photos: renters, hosts and staff attach photos (Media's public images) to a case's messages. An entry
-- keeps the image ids; support.images is Support's copy of Media's answers about them (who uploaded, the URLs).

ALTER TABLE support.case_entries ALTER COLUMN text DROP NOT NULL;
ALTER TABLE support.case_entries ADD COLUMN photo_ids JSONB NOT NULL DEFAULT '[]'::jsonb;
ALTER TABLE support.case_entries ADD CONSTRAINT case_entries_text_or_photos
    CHECK (text IS NOT NULL OR jsonb_array_length(photo_ids) > 0);
ALTER TABLE support.case_entries_aud ADD COLUMN photo_ids JSONB;

CREATE TABLE support.images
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

CREATE TABLE support.images_aud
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
