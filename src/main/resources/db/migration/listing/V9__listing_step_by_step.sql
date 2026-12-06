-- Listing a car step by step ("List your car"): a listing is created empty (IN_PROGRESS) and filled in step by step,
-- so every column of a step is NULL until the host does that step. New steps: car condition, goals, monthly trips,
-- availability, description, photos (Media images with their permanent URLs, as JSON), safety standards. New statuses: IN_PROGRESS (was DRAFT), SUBMITTED,
-- PAUSED.

ALTER TABLE listing.listings
    ALTER COLUMN make DROP NOT NULL,
    ALTER COLUMN model DROP NOT NULL,
    ALTER COLUMN production_year DROP NOT NULL,
    ALTER COLUMN plate DROP NOT NULL,
    ALTER COLUMN body_type DROP NOT NULL,
    ALTER COLUMN transmission DROP NOT NULL,
    ALTER COLUMN fuel_type DROP NOT NULL,
    ALTER COLUMN seats DROP NOT NULL,
    ALTER COLUMN doors DROP NOT NULL,
    ALTER COLUMN latitude DROP NOT NULL,
    ALTER COLUMN longitude DROP NOT NULL,
    ALTER COLUMN address DROP NOT NULL,
    ALTER COLUMN city DROP NOT NULL,
    ALTER COLUMN daily_price_amount DROP NOT NULL,
    ALTER COLUMN daily_price_currency DROP NOT NULL,
    ADD COLUMN odometer                         VARCHAR(30),
    ADD COLUMN clean_title                      BOOLEAN,
    ADD COLUMN sharing_goals                    JSONB       NOT NULL DEFAULT '[]',
    ADD COLUMN car_usage                        VARCHAR(30),
    ADD COLUMN monthly_sharing_target           VARCHAR(30),
    ADD COLUMN advance_notice                   VARCHAR(20),
    ADD COLUMN min_trip_days                    INTEGER,
    ADD COLUMN max_trip_days                    INTEGER,
    ADD COLUMN description                      VARCHAR(2000),
    ADD COLUMN photos                           JSONB       NOT NULL DEFAULT '[]',
    ADD COLUMN safety_standards_version         VARCHAR(20),
    ADD COLUMN safety_standards_acknowledged_on DATE,
    ADD COLUMN completed_steps                  JSONB       NOT NULL DEFAULT '[]';

-- Listings created before this change were made in one go: car, availability (one day's notice, trips of 1 to 30
-- days), vehicle details and photos are done.
UPDATE listing.listings
SET status          = CASE status WHEN 'DRAFT' THEN 'IN_PROGRESS' ELSE status END,
    advance_notice  = 'ONE_DAY',
    min_trip_days   = 1,
    max_trip_days   = 30,
    completed_steps = '["CAR", "AVAILABILITY", "VEHICLE_DETAILS", "PHOTOS"]';

ALTER TABLE audit.listings_aud
    ADD COLUMN odometer                         VARCHAR(30),
    ADD COLUMN clean_title                      BOOLEAN,
    ADD COLUMN sharing_goals                    JSONB,
    ADD COLUMN car_usage                        VARCHAR(30),
    ADD COLUMN monthly_sharing_target           VARCHAR(30),
    ADD COLUMN advance_notice                   VARCHAR(20),
    ADD COLUMN min_trip_days                    INTEGER,
    ADD COLUMN max_trip_days                    INTEGER,
    ADD COLUMN description                      VARCHAR(2000),
    ADD COLUMN photos                           JSONB,
    ADD COLUMN safety_standards_version         VARCHAR(20),
    ADD COLUMN safety_standards_acknowledged_on DATE,
    ADD COLUMN completed_steps                  JSONB;

UPDATE audit.listings_aud SET status = 'IN_PROGRESS' WHERE status = 'DRAFT';

CREATE INDEX listings_host_status_idx ON listing.listings (host_id, status);

-- Listing's copy of the public images hosts uploaded and Media processed (from Media's ImageProcessed): owner and
-- permanent URLs, to fill in listing photos.
CREATE TABLE listing.host_images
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
CREATE INDEX host_images_host_id_idx ON listing.host_images (host_id);

CREATE TABLE audit.host_images_aud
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
