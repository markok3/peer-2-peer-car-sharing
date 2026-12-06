CREATE TABLE listing.hosts
(
    id         UUID                        NOT NULL PRIMARY KEY,
    active     BOOLEAN                     NOT NULL,
    created_at TIMESTAMP(6) NOT NULL,
    created_by VARCHAR(100)                NOT NULL,
    updated_at TIMESTAMP(6),
    updated_by VARCHAR(100),
    deleted    BOOLEAN                     NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP(6),
    version    BIGINT                      NOT NULL DEFAULT 0
);

CREATE TABLE listing.listings
(
    id                   UUID                        NOT NULL PRIMARY KEY,
    host_id              UUID                        NOT NULL,
    -- car
    make                 VARCHAR(50)                 NOT NULL,
    model                VARCHAR(50)                 NOT NULL,
    production_year      INTEGER                     NOT NULL,
    plate                VARCHAR(15)                 NOT NULL,
    vin                  VARCHAR(17),
    body_type            VARCHAR(20)                 NOT NULL,
    transmission         VARCHAR(20)                 NOT NULL,
    fuel_type            VARCHAR(20)                 NOT NULL,
    seats                INTEGER                     NOT NULL,
    doors                INTEGER                     NOT NULL,
    features             JSONB                       NOT NULL DEFAULT '[]',
    -- rental terms
    min_age              INTEGER                     NOT NULL,
    min_license_years    INTEGER                     NOT NULL,
    daily_mileage_limit  INTEGER,
    smoking_allowed      BOOLEAN                     NOT NULL,
    pets_allowed         BOOLEAN                     NOT NULL,
    -- location
    latitude             DOUBLE PRECISION            NOT NULL,
    longitude            DOUBLE PRECISION            NOT NULL,
    address              VARCHAR(255)                NOT NULL,
    city                 VARCHAR(100)                NOT NULL,
    -- price
    daily_price_amount   NUMERIC(10, 2)              NOT NULL CHECK (daily_price_amount > 0),
    daily_price_currency VARCHAR(3)                  NOT NULL,
    photo_urls           JSONB                       NOT NULL DEFAULT '[]',
    status               VARCHAR(20)                 NOT NULL,
    created_at           TIMESTAMP(6) NOT NULL,
    created_by           VARCHAR(100)                NOT NULL,
    updated_at           TIMESTAMP(6),
    updated_by           VARCHAR(100),
    deleted              BOOLEAN                     NOT NULL DEFAULT FALSE,
    deleted_at           TIMESTAMP(6),
    version              BIGINT                      NOT NULL DEFAULT 0
);
CREATE INDEX listings_host_id_idx ON listing.listings (host_id);
CREATE INDEX listings_search_idx ON listing.listings (status, latitude, longitude);

CREATE TABLE audit.hosts_aud
(
    rev        BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype    SMALLINT,
    id         UUID   NOT NULL,
    active     BOOLEAN,
    created_at TIMESTAMP(6),
    created_by VARCHAR(100),
    updated_at TIMESTAMP(6),
    updated_by VARCHAR(100),
    deleted    BOOLEAN,
    deleted_at TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);

CREATE TABLE audit.listings_aud
(
    rev                  BIGINT NOT NULL REFERENCES audit.revisions (id),
    revtype              SMALLINT,
    id                   UUID   NOT NULL,
    host_id              UUID,
    make                 VARCHAR(50),
    model                VARCHAR(50),
    production_year      INTEGER,
    plate                VARCHAR(15),
    vin                  VARCHAR(17),
    body_type            VARCHAR(20),
    transmission         VARCHAR(20),
    fuel_type            VARCHAR(20),
    seats                INTEGER,
    doors                INTEGER,
    features             JSONB,
    min_age              INTEGER,
    min_license_years    INTEGER,
    daily_mileage_limit  INTEGER,
    smoking_allowed      BOOLEAN,
    pets_allowed         BOOLEAN,
    latitude             DOUBLE PRECISION,
    longitude            DOUBLE PRECISION,
    address              VARCHAR(255),
    city                 VARCHAR(100),
    daily_price_amount   NUMERIC(10, 2),
    daily_price_currency VARCHAR(3),
    photo_urls           JSONB,
    status               VARCHAR(20),
    created_at           TIMESTAMP(6),
    created_by           VARCHAR(100),
    updated_at           TIMESTAMP(6),
    updated_by           VARCHAR(100),
    deleted              BOOLEAN,
    deleted_at           TIMESTAMP(6),
    PRIMARY KEY (rev, id)
);
