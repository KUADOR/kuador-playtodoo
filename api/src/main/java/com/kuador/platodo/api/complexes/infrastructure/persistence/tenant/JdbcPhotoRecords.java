package com.kuador.platodo.api.complexes.infrastructure.persistence.tenant;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import org.springframework.jdbc.core.simple.JdbcClient;

import com.kuador.platodo.api.complexes.application.port.out.PhotoRecords;
import com.kuador.platodo.api.complexes.domain.photo.PhotoAlbum;
import com.kuador.platodo.api.complexes.domain.photo.PhotoFormat;

/**
 * PostgreSQL adapter of {@link PhotoRecords} on {@code complex_photo}. Table names are unqualified: the tenant schema
 * comes from the connection search_path set by Tenancy.
 */
public final class JdbcPhotoRecords implements PhotoRecords {

    /** Transaction-scoped advisory lock per tenant schema, so tenants never wait for each other. */
    private static final String LOCK_ALBUM = """
            SELECT 1 FROM (SELECT pg_advisory_xact_lock(hashtextextended(current_schema() || ':complex_photo', 0)))
                AS album_lock
            """;

    private static final String IDS_IN_ORDER = "SELECT id FROM complex_photo ORDER BY position";

    private static final String FORMAT_OF = "SELECT media_type FROM complex_photo WHERE id = :id";

    private static final String INSERT_LAST = """
            INSERT INTO complex_photo (id, media_type, position, created_at)
            SELECT :id, :mediaType, COALESCE(MAX(position), 0) + 1, :createdAt FROM complex_photo
            """;

    private static final String DELETE = "DELETE FROM complex_photo WHERE id = :id";

    private static final String SET_POSITION = "UPDATE complex_photo SET position = :position WHERE id = :id";

    private final JdbcClient jdbc;

    /** {@code jdbc} must reach the schema of the resolved tenant. */
    public JdbcPhotoRecords(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public void lockAlbum() {
        jdbc.sql(LOCK_ALBUM).query(Integer.class).single();
    }

    @Override
    public PhotoAlbum album() {
        return new PhotoAlbum(jdbc.sql(IDS_IN_ORDER).query(UUID.class).list());
    }

    @Override
    public Optional<PhotoFormat> formatOf(UUID photoId) {
        return jdbc.sql(FORMAT_OF).param("id", photoId).query(String.class).optional().map(PhotoFormat::ofMediaType);
    }

    @Override
    public void add(UUID photoId, PhotoFormat format, Instant at) {
        jdbc.sql(INSERT_LAST)
                .param("id", photoId)
                .param("mediaType", format.mediaType())
                .param("createdAt", OffsetDateTime.ofInstant(at, ZoneOffset.UTC))
                .update();
    }

    @Override
    public void remove(UUID photoId) {
        jdbc.sql(DELETE).param("id", photoId).update();
    }

    /** At most 5 rows; the unique position is checked at commit, so intermediate duplicates are allowed. */
    @Override
    public void reorder(PhotoAlbum album) {
        List<UUID> photoIds = album.photoIds();
        for (int index = 0; index < photoIds.size(); index++) {
            jdbc.sql(SET_POSITION).param("position", index + 1).param("id", photoIds.get(index)).update();
        }
    }
}
