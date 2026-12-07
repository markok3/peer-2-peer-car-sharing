-- Reviews (docs/reviews/reviews-v1-plan.md): one row per ended trip with both sides' reviews, the host's reply and
-- staff removals. Own schema; listing_id, renter_id and host_id are ids from other modules, never foreign keys. The
-- reviews' columns are all NULL until written. Versions V95-V99 are kept for Reviews (V90-V94: host dashboard).
CREATE SCHEMA IF NOT EXISTS reviews;

CREATE TABLE reviews.trip_reviews
(
    booking_id                   UUID          NOT NULL PRIMARY KEY,
    listing_id                   UUID          NOT NULL,
    renter_id                    UUID          NOT NULL,
    host_id                      UUID          NOT NULL,
    car_name                     VARCHAR(200),
    renter_name                  VARCHAR(200)  NOT NULL,
    host_name                    VARCHAR(200)  NOT NULL,
    trip_ended_on                DATE          NOT NULL,
    status                       VARCHAR(20)   NOT NULL,
    closes_at                    TIMESTAMP(6)  NOT NULL,
    published_at                 TIMESTAMP(6),
    car_review_rating            INTEGER,
    car_review_cleanliness       INTEGER,
    car_review_maintenance       INTEGER,
    car_review_communication     INTEGER,
    car_review_convenience       INTEGER,
    car_review_accuracy          INTEGER,
    car_review_comment           VARCHAR(1000),
    car_review_written_at        TIMESTAMP(6),
    renter_review_rating         INTEGER,
    renter_review_communication  INTEGER,
    renter_review_cleanliness    INTEGER,
    renter_review_rules_followed INTEGER,
    renter_review_comment        VARCHAR(1000),
    renter_review_written_at     TIMESTAMP(6),
    host_reply_text              VARCHAR(1000),
    host_reply_replied_at        TIMESTAMP(6),
    car_review_removal_reason    VARCHAR(40),
    car_review_removal_note      VARCHAR(500),
    car_review_removed_at        TIMESTAMP(6),
    renter_review_removal_reason VARCHAR(40),
    renter_review_removal_note   VARCHAR(500),
    renter_review_removed_at     TIMESTAMP(6),
    car_review_shown             BOOLEAN       NOT NULL DEFAULT FALSE,
    renter_review_shown          BOOLEAN       NOT NULL DEFAULT FALSE,
    created_at                   TIMESTAMP(6)  NOT NULL,
    created_by                   VARCHAR(100)  NOT NULL,
    updated_at                   TIMESTAMP(6),
    updated_by                   VARCHAR(100),
    deleted                      BOOLEAN       NOT NULL DEFAULT FALSE,
    deleted_at                   TIMESTAMP(6),
    version                      BIGINT        NOT NULL DEFAULT 0,
    CONSTRAINT trip_reviews_status_check CHECK (status IN ('OPEN', 'PUBLISHED', 'CLOSED')),
    CONSTRAINT trip_reviews_car_stars_check CHECK (car_review_rating BETWEEN 1 AND 5),
    CONSTRAINT trip_reviews_renter_stars_check CHECK (renter_review_rating BETWEEN 1 AND 5)
);
-- A car page's reviews and rating, a host's reviews and rating, a renter's reviews, and the period job.
CREATE INDEX trip_reviews_listing_shown_idx ON reviews.trip_reviews (listing_id, published_at DESC) WHERE car_review_shown;
CREATE INDEX trip_reviews_host_shown_idx ON reviews.trip_reviews (host_id, published_at DESC) WHERE car_review_shown;
CREATE INDEX trip_reviews_renter_shown_idx ON reviews.trip_reviews (renter_id, published_at DESC) WHERE renter_review_shown;
CREATE INDEX trip_reviews_open_idx ON reviews.trip_reviews (closes_at) WHERE status = 'OPEN';
CREATE INDEX trip_reviews_renter_status_idx ON reviews.trip_reviews (renter_id, status);
CREATE INDEX trip_reviews_host_status_idx ON reviews.trip_reviews (host_id, status);

CREATE TABLE reviews.trip_reviews_aud
(
    rev                          BIGINT        NOT NULL REFERENCES audit.revisions (id),
    revtype                      SMALLINT,
    booking_id                   UUID,
    listing_id                   UUID,
    renter_id                    UUID,
    host_id                      UUID,
    car_name                     VARCHAR(200),
    renter_name                  VARCHAR(200),
    host_name                    VARCHAR(200),
    trip_ended_on                DATE,
    status                       VARCHAR(20),
    closes_at                    TIMESTAMP(6),
    published_at                 TIMESTAMP(6),
    car_review_rating            INTEGER,
    car_review_cleanliness       INTEGER,
    car_review_maintenance       INTEGER,
    car_review_communication     INTEGER,
    car_review_convenience       INTEGER,
    car_review_accuracy          INTEGER,
    car_review_comment           VARCHAR(1000),
    car_review_written_at        TIMESTAMP(6),
    renter_review_rating         INTEGER,
    renter_review_communication  INTEGER,
    renter_review_cleanliness    INTEGER,
    renter_review_rules_followed INTEGER,
    renter_review_comment        VARCHAR(1000),
    renter_review_written_at     TIMESTAMP(6),
    host_reply_text              VARCHAR(1000),
    host_reply_replied_at        TIMESTAMP(6),
    car_review_removal_reason    VARCHAR(40),
    car_review_removal_note      VARCHAR(500),
    car_review_removed_at        TIMESTAMP(6),
    renter_review_removal_reason VARCHAR(40),
    renter_review_removal_note   VARCHAR(500),
    renter_review_removed_at     TIMESTAMP(6),
    car_review_shown             BOOLEAN,
    renter_review_shown          BOOLEAN,
    created_at                   TIMESTAMP(6),
    created_by                   VARCHAR(100),
    updated_at                   TIMESTAMP(6),
    updated_by                   VARCHAR(100),
    deleted                      BOOLEAN,
    deleted_at                   TIMESTAMP(6),
    PRIMARY KEY (rev, booking_id)
);
