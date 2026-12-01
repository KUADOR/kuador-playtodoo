-- Complexes and courts: public profile and photos of one sports complex (tenant schema, ADR-008 D9 and D12).
-- City and zone point to the location catalog of the global schema without a foreign key across schemas: the
-- application checks them when the owner saves. The point keeps latitude and longitude only (no reverse geocoding).
-- A complex has one profile: the row is keyed by a constant.
CREATE TABLE complex_profile (
    singleton     boolean       PRIMARY KEY DEFAULT true CHECK (singleton),
    name          varchar(120)  NOT NULL,
    address       varchar(200)  NOT NULL,
    neighborhood  varchar(80),
    latitude      numeric(9, 6) NOT NULL CHECK (latitude BETWEEN -90 AND 90),
    longitude     numeric(9, 6) NOT NULL CHECK (longitude BETWEEN -180 AND 180),
    city_id       uuid          NOT NULL,
    zone_id       uuid          NOT NULL,
    updated_at    timestamptz   NOT NULL
);

-- The bytes of each photo live in the photo store as {tenant id}/{id}.{extension}; the row keeps its format and its
-- position (1 is the cover). A complex has at most 5 photos. Positions are unique at commit, so a reorder can move
-- them one row at a time.
CREATE TABLE complex_photo (
    id          uuid         PRIMARY KEY,
    media_type  varchar(16)  NOT NULL CHECK (media_type IN ('image/jpeg', 'image/png', 'image/webp')),
    position    smallint     NOT NULL CHECK (position BETWEEN 1 AND 5),
    created_at  timestamptz  NOT NULL,
    CONSTRAINT complex_photo_position_unique UNIQUE (position) DEFERRABLE INITIALLY DEFERRED
);
