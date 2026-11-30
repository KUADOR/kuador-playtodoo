-- Locations (ADR-008, decisions D12 and D19 to D24; PLATODO-140): catalog of cities (cantons) and zones (urban and
-- rural parishes) of Ecuador. Reference data only: it holds no data of any complex. Cities and zones are never
-- deleted, only deactivated (D20), so the complexes that use them keep their location.
-- search_name is the name in lower case, without diacritics and with single spaces, computed by the api
-- (LocationSearchText) when saving: suggestions and uniqueness ignore case and accents without the unaccent extension
-- (D6).

CREATE TABLE location_city (
    id            uuid        PRIMARY KEY,
    name          varchar(80) NOT NULL CHECK (btrim(name) <> ''),
    search_name   varchar(80) NOT NULL CHECK (search_name <> ''),
    country_code  varchar(2)  NOT NULL CHECK (country_code = 'EC'),
    dpa_code      varchar(4)  CHECK (dpa_code ~ '^[0-9]{4}$'),
    active        boolean     NOT NULL
);

CREATE UNIQUE INDEX location_city_name_unique ON location_city (country_code, search_name);
CREATE UNIQUE INDEX location_city_dpa_code_unique ON location_city (dpa_code);

CREATE TABLE location_zone (
    id           uuid        PRIMARY KEY,
    city_id      uuid        NOT NULL REFERENCES location_city (id),
    name         varchar(80) NOT NULL CHECK (btrim(name) <> ''),
    search_name  varchar(80) NOT NULL CHECK (search_name <> ''),
    type         varchar(5)  NOT NULL CHECK (type IN ('URBAN', 'RURAL')),
    dpa_code     varchar(6)  CHECK (dpa_code ~ '^[0-9]{6}$'),
    active       boolean     NOT NULL
);

CREATE UNIQUE INDEX location_zone_name_unique ON location_zone (city_id, search_name);
CREATE UNIQUE INDEX location_zone_dpa_code_unique ON location_zone (dpa_code);
-- Prefix search of zone suggestions (LIKE 'text%').
CREATE INDEX location_zone_search_name_idx ON location_zone (search_name text_pattern_ops);

-- Audit of every change made by Kuador from the backoffice (who, when, which city or zone, values before and after).
-- Insert only. It is not data of a complex, so no reason is asked (ADR-003 does not apply). The initial load of the
-- migrations is not recorded here: the migration file is its record.
CREATE TABLE location_change (
    id             uuid        PRIMARY KEY,
    location_kind  varchar(4)  NOT NULL CHECK (location_kind IN ('CITY', 'ZONE')),
    location_id    uuid        NOT NULL,
    action         varchar(7)  NOT NULL CHECK (action IN ('CREATED', 'UPDATED')),
    name_before    varchar(80),
    active_before  boolean,
    name_after     varchar(80) NOT NULL,
    active_after   boolean     NOT NULL,
    changed_by     uuid        NOT NULL REFERENCES platform_user (id),
    changed_at     timestamptz NOT NULL,
    CONSTRAINT location_change_before_only_on_update
        CHECK ((action = 'CREATED') = (name_before IS NULL AND active_before IS NULL))
);

CREATE INDEX location_change_location_idx ON location_change (location_kind, location_id, changed_at DESC);
