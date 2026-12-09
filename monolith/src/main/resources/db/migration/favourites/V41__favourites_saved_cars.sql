-- Favourites (docs/favourites/favourites-v1-saved-cars.md): the cars a renter saved with the heart, and Favourites'
-- local copy of each listed car as its card shows it. Own schema; renter_id and listing_id are ids from other modules,
-- never foreign keys.
CREATE SCHEMA IF NOT EXISTS favourites;

CREATE TABLE favourites.favourites
(
    id         UUID         NOT NULL PRIMARY KEY,
    renter_id  UUID         NOT NULL,
    listing_id UUID         NOT NULL,
    status     VARCHAR(20)  NOT NULL,
    saved_at   TIMESTAMP(6) NOT NULL,
    removed_at TIMESTAMP(6),
    created_at TIMESTAMP(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at TIMESTAMP(6),
    updated_by VARCHAR(100),
    deleted    BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP(6),
    version    BIGINT       NOT NULL DEFAULT 0,
    CONSTRAINT favourites_one_per_renter_and_car UNIQUE (renter_id, listing_id)
);
CREATE INDEX favourites_renter_saved_idx ON favourites.favourites (renter_id, status, saved_at DESC);

CREATE TABLE favourites.favourites_aud
(
    rev        BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype    SMALLINT,
    id         UUID   NOT NULL,
    renter_id  UUID,
    listing_id UUID,
    status     VARCHAR(20),
    saved_at   TIMESTAMP(6),
    removed_at TIMESTAMP(6),
    created_at TIMESTAMP(6),
    created_by VARCHAR(100),
    updated_at TIMESTAMP(6),
    updated_by VARCHAR(100),
    deleted    BOOLEAN,
    deleted_at TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

-- Local copy of listed cars (from Listing's events, or Listing's open host service the first time a car listed before
-- this module existed is saved). Its id is the listing's id.
CREATE TABLE favourites.cars
(
    listing_id           UUID           NOT NULL PRIMARY KEY,
    car_name             VARCHAR(200),
    thumbnail_url        VARCHAR(1000),
    city                 VARCHAR(200),
    daily_price_amount   NUMERIC(12, 2) NOT NULL,
    daily_price_currency VARCHAR(3)     NOT NULL,
    status               VARCHAR(20)    NOT NULL,
    created_at           TIMESTAMP(6)   NOT NULL,
    created_by           VARCHAR(100)   NOT NULL,
    updated_at           TIMESTAMP(6),
    updated_by           VARCHAR(100),
    deleted              BOOLEAN        NOT NULL DEFAULT FALSE,
    deleted_at           TIMESTAMP(6),
    version              BIGINT         NOT NULL DEFAULT 0
);

CREATE TABLE favourites.cars_aud
(
    rev                  BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype              SMALLINT,
    listing_id           UUID   NOT NULL,
    car_name             VARCHAR(200),
    thumbnail_url        VARCHAR(1000),
    city                 VARCHAR(200),
    daily_price_amount   NUMERIC(12, 2),
    daily_price_currency VARCHAR(3),
    status               VARCHAR(20),
    created_at           TIMESTAMP(6),
    created_by           VARCHAR(100),
    updated_at           TIMESTAMP(6),
    updated_by           VARCHAR(100),
    deleted              BOOLEAN,
    deleted_at           TIMESTAMP(6),
    PRIMARY KEY (rev, listing_id)
);
