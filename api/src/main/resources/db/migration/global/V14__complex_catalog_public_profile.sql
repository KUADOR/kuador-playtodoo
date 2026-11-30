-- Complexes and courts: public profile in the global catalog of complexes (ADR-008, D13, D15, D21; PLATODO-140).
-- Only public columns. City and zone are kept by id: their names are read with a join, so a rename by Kuador needs no
-- event (D21). The profile columns are written by the catalog sync from PublicProfileChanged (after the commit of the
-- complex, idempotent upsert by tenant_id); active is written by the lifecycle sync from TenantStatusChanged
-- (synchronous, ADR-014). A complex is visible only while it is active and its profile is complete.

ALTER TABLE complex_catalog
    ADD COLUMN address             varchar(200),
    ADD COLUMN latitude            numeric(9, 6) CHECK (latitude BETWEEN -90 AND 90),
    ADD COLUMN longitude           numeric(9, 6) CHECK (longitude BETWEEN -180 AND 180),
    ADD COLUMN city_id             uuid REFERENCES location_city (id),
    ADD COLUMN zone_id             uuid REFERENCES location_zone (id),
    -- Price per hour of the active courts, in cents of USD; null when no court has a price.
    ADD COLUMN min_price_cents     bigint CHECK (min_price_cents >= 0),
    ADD COLUMN max_price_cents     bigint,
    ADD COLUMN cover_photo_url     varchar(2048),
    ADD COLUMN profile_complete    boolean NOT NULL DEFAULT false,
    ADD COLUMN active              boolean NOT NULL DEFAULT false,
    -- When the profile snapshot applied to the row happened: an older snapshot delivered late never overwrites it.
    ADD COLUMN profile_changed_at  timestamptz,
    ADD CONSTRAINT complex_catalog_point_complete CHECK ((latitude IS NULL) = (longitude IS NULL)),
    ADD CONSTRAINT complex_catalog_price_range CHECK (
        (min_price_cents IS NULL AND max_price_cents IS NULL)
        OR (min_price_cents IS NOT NULL AND max_price_cents IS NOT NULL AND min_price_cents <= max_price_cents));

-- Until now visible meant ACTIVE. No complex has a public profile yet, so none stays visible (D13).
UPDATE complex_catalog SET active = visible;

ALTER TABLE complex_catalog
    ALTER COLUMN profile_complete DROP DEFAULT,
    ALTER COLUMN active DROP DEFAULT,
    DROP COLUMN visible;

ALTER TABLE complex_catalog
    ADD COLUMN visible boolean GENERATED ALWAYS AS (active AND profile_complete) STORED;

-- One current subdomain per complex (ADR-012), so one row per subdomain.
CREATE UNIQUE INDEX complex_catalog_subdomain_unique ON complex_catalog (subdomain);
-- Search by distance (bounding box first, D3) and by zone, over visible complexes only.
CREATE INDEX complex_catalog_visible_point_idx ON complex_catalog (latitude, longitude) WHERE visible;
CREATE INDEX complex_catalog_visible_zone_idx ON complex_catalog (zone_id) WHERE visible;
