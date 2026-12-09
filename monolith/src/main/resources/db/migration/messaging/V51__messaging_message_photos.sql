-- Messaging v2 (docs/messaging/messaging-v2-photos-and-live-new-chats.md): photos in messages.
-- A message keeps its photos as JSONB (image id, spec version, size, permanent URLs, rejected); awaiting_photos marks
-- messages with a photo Media's answer has not reached yet, so the ImageProcessed listener finds them quickly.
ALTER TABLE messaging.messages
    ADD COLUMN photos          JSONB   NOT NULL DEFAULT '[]',
    ADD COLUMN awaiting_photos BOOLEAN NOT NULL DEFAULT FALSE;
CREATE INDEX messages_awaiting_photos_idx ON messaging.messages (sender_id) WHERE awaiting_photos;

ALTER TABLE messaging.messages_aud
    ADD COLUMN photos          JSONB,
    ADD COLUMN awaiting_photos BOOLEAN;

-- Messaging's copy of the public images renters and hosts uploaded and Media processed (ImageProcessed): whose they
-- are and their permanent URLs. The id is Media's image id, never a foreign key.
CREATE TABLE messaging.participant_images
(
    id            UUID          NOT NULL PRIMARY KEY,
    uploader_role VARCHAR(20)   NOT NULL,
    uploader_id   UUID          NOT NULL,
    spec_version  INT           NOT NULL,
    width         INT           NOT NULL,
    height        INT           NOT NULL,
    thumbnail_url VARCHAR(1000) NOT NULL,
    small_url     VARCHAR(1000) NOT NULL,
    medium_url    VARCHAR(1000) NOT NULL,
    large_url     VARCHAR(1000) NOT NULL,
    created_at    TIMESTAMP(6)  NOT NULL,
    created_by    VARCHAR(100)  NOT NULL,
    updated_at    TIMESTAMP(6),
    updated_by    VARCHAR(100),
    deleted       BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at    TIMESTAMP(6),
    version       BIGINT        NOT NULL DEFAULT 0
);

CREATE TABLE messaging.participant_images_aud
(
    rev           BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype       SMALLINT,
    id            UUID   NOT NULL,
    uploader_role VARCHAR(20),
    uploader_id   UUID,
    spec_version  INT,
    width         INT,
    height        INT,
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
