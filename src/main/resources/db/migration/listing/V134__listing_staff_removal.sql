-- Support v6, slice 2: staff remove a listing from the platform (status REMOVED) with a statement of reasons
-- (EU Digital Services Act, Art. 17) and may restore it. The status column is VARCHAR(20) without a check constraint.
ALTER TABLE listing.listings
    ADD COLUMN removal_reason        VARCHAR(30),
    ADD COLUMN removal_statement     VARCHAR(2000),
    ADD COLUMN removal_by            UUID,
    ADD COLUMN removal_at            TIMESTAMP(6),
    ADD COLUMN removal_status_before VARCHAR(20);

ALTER TABLE listing.listings_aud
    ADD COLUMN removal_reason        VARCHAR(30),
    ADD COLUMN removal_statement     VARCHAR(2000),
    ADD COLUMN removal_by            UUID,
    ADD COLUMN removal_at            TIMESTAMP(6),
    ADD COLUMN removal_status_before VARCHAR(20);
