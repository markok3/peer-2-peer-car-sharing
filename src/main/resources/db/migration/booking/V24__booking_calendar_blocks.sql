-- Days a host blocks on a car's calendar (booking plan v5). Never removed: unblocked ones have active = false.
CREATE TABLE booking.calendar_blocks
(
    id         UUID         NOT NULL PRIMARY KEY,
    listing_id UUID         NOT NULL REFERENCES booking.car_calendars (listing_id),
    start_date DATE         NOT NULL,
    end_date   DATE         NOT NULL,
    note       VARCHAR(200),
    active     BOOLEAN      NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    created_by VARCHAR(100) NOT NULL,
    updated_at TIMESTAMP(6),
    updated_by VARCHAR(100),
    deleted    BOOLEAN      NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP(6),
    version    BIGINT       NOT NULL DEFAULT 0,
    CHECK (end_date > start_date)
);
CREATE INDEX calendar_blocks_listing_idx ON booking.calendar_blocks (listing_id, start_date);

CREATE TABLE booking.calendar_blocks_aud
(
    rev        BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype    SMALLINT,
    id         UUID   NOT NULL,
    listing_id UUID,
    start_date DATE,
    end_date   DATE,
    note       VARCHAR(200),
    active     BOOLEAN,
    created_at TIMESTAMP(6),
    created_by VARCHAR(100),
    updated_at TIMESTAMP(6),
    updated_by VARCHAR(100),
    deleted    BOOLEAN,
    deleted_at TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);
