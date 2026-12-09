-- Messaging v2, revised (docs/messaging/messaging-v2-photos-and-live-new-chats.md, "Revision: photos are worked out
-- when read"): a message keeps only its photos' image ids; whether a photo is processing, ready or rejected comes from
-- messaging.participant_images whenever the message is read, so Media's answer and the message may arrive in either
-- order. The V51 column messages.photos (copies of the photo state) is no longer mapped; it stays, like
-- listing.listings.photo_urls, and its image ids are copied over.
ALTER TABLE messaging.messages
    ADD COLUMN photo_ids JSONB NOT NULL DEFAULT '[]';

UPDATE messaging.messages
SET photo_ids = (SELECT jsonb_agg(photo -> 'imageId' ORDER BY position)
                 FROM jsonb_array_elements(photos) WITH ORDINALITY AS attached(photo, position))
WHERE jsonb_array_length(photos) > 0;

ALTER TABLE messaging.messages_aud
    ADD COLUMN photo_ids JSONB;

-- The copy now also keeps rejected images (no size or URLs), so a photo Media refused shows as rejected.
ALTER TABLE messaging.participant_images
    ADD COLUMN status VARCHAR(20) NOT NULL DEFAULT 'READY',
    ALTER COLUMN thumbnail_url DROP NOT NULL,
    ALTER COLUMN small_url DROP NOT NULL,
    ALTER COLUMN medium_url DROP NOT NULL,
    ALTER COLUMN large_url DROP NOT NULL;

ALTER TABLE messaging.participant_images_aud
    ADD COLUMN status VARCHAR(20);

-- Photos V51 marked rejected: keep them rejected (their image is unknown to participant_images, so it would otherwise
-- show as processing).
INSERT INTO messaging.participant_images (id, uploader_role, uploader_id, status, spec_version, width, height,
                                          created_at, created_by)
SELECT DISTINCT (photo ->> 'imageId')::uuid, m.sender_role, m.sender_id, 'REJECTED', 0, 0, 0, now(), 'SYSTEM'
FROM messaging.messages m
         CROSS JOIN LATERAL jsonb_array_elements(m.photos) AS photo
WHERE (photo ->> 'rejected')::boolean
ON CONFLICT (id) DO NOTHING;
