package com.kuador.platodo.api.complexes.infrastructure.persistence.tenant;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;

import com.kuador.platodo.api.complexes.application.port.out.ProfileStore;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.GeoPoint;
import com.kuador.platodo.api.complexes.domain.profile.ComplexProfile;

/**
 * PostgreSQL adapter of {@link ProfileStore} on {@code complex_profile}. Table names are unqualified: the tenant schema
 * comes from the connection search_path set by Tenancy.
 */
public final class JdbcProfileStore implements ProfileStore {

    private static final String SELECT = """
            SELECT name, address, neighborhood, latitude, longitude, city_id, zone_id FROM complex_profile
            """;

    private static final String UPSERT = """
            INSERT INTO complex_profile (name, address, neighborhood, latitude, longitude, city_id, zone_id,
                                         updated_at)
            VALUES (:name, :address, :neighborhood, :latitude, :longitude, :cityId, :zoneId, :updatedAt)
            ON CONFLICT (singleton) DO UPDATE SET
                name = EXCLUDED.name, address = EXCLUDED.address, neighborhood = EXCLUDED.neighborhood,
                latitude = EXCLUDED.latitude, longitude = EXCLUDED.longitude, city_id = EXCLUDED.city_id,
                zone_id = EXCLUDED.zone_id, updated_at = EXCLUDED.updated_at
            """;

    private final JdbcClient jdbc;

    /** {@code jdbc} must reach the schema of the resolved tenant. */
    public JdbcProfileStore(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<ComplexProfile> find() {
        return jdbc.sql(SELECT).query(JdbcProfileStore::toProfile).optional();
    }

    @Override
    public void save(ComplexProfile profile, Instant at) {
        jdbc.sql(UPSERT)
                .param("name", profile.name())
                .param("address", profile.address())
                .param("neighborhood", profile.neighborhood())
                .param("latitude", profile.location().latitude())
                .param("longitude", profile.location().longitude())
                .param("cityId", profile.cityId())
                .param("zoneId", profile.zoneId())
                .param("updatedAt", OffsetDateTime.ofInstant(at, ZoneOffset.UTC))
                .update();
    }

    private static ComplexProfile toProfile(ResultSet row, int rowNumber) throws SQLException {
        return new ComplexProfile(
                row.getString("name"),
                row.getString("address"),
                row.getString("neighborhood"),
                new GeoPoint(row.getBigDecimal("latitude"), row.getBigDecimal("longitude")),
                row.getObject("city_id", UUID.class),
                row.getObject("zone_id", UUID.class));
    }
}
