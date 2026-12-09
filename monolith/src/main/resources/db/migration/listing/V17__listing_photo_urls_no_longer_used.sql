-- Listings have one photo model: Media images in photos (JSONB list of CarPhoto). The plain links in photo_urls
-- (demo data from before the Media module) are no longer mapped or written. The column and its rows stay (no data is
-- dropped); new rows get its default '[]'.

COMMENT ON COLUMN listing.listings.photo_urls IS
    'No longer used: listings show only Media photos (column photos). Kept so that old rows are not lost.';
COMMENT ON COLUMN listing.listings_aud.photo_urls IS
    'No longer used (see listing.listings.photo_urls).';
