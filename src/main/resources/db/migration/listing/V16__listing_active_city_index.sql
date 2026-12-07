-- GET /api/v1/listings/cities groups active listings by city in the database (lower(trim(city))), and browsing by
-- city filters on the same expression. This partial index covers exactly those rows: active and not soft-deleted.

CREATE INDEX listings_active_city_idx ON listing.listings (lower(trim(city)))
    WHERE status = 'ACTIVE' AND deleted = FALSE;
