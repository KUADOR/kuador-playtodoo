package com.kuador.platodo.api.complexes.infrastructure.persistence.global;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import com.kuador.platodo.api.complexes.application.port.out.CatalogCard;
import com.kuador.platodo.api.complexes.application.port.out.NearbyComplexCatalog;
import com.kuador.platodo.api.complexes.application.port.out.ZoneComplexCatalog;
import com.kuador.platodo.api.complexes.application.port.out.ZoneSuggestionCatalog;
import com.kuador.platodo.api.complexes.domain.search.BoundingBox;
import com.kuador.platodo.api.complexes.domain.search.ResultPage;
import com.kuador.platodo.api.complexes.domain.search.SearchPoint;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import jakarta.persistence.Tuple;

/**
 * The search of complexes over the global schema only (ADR-008, justified query exception): every statement reads
 * {@code complex_catalog}, {@code location_zone} and {@code location_city}, public columns only, and never a tenant
 * schema. {@code {h-schema}} is replaced by Hibernate with the default schema of the global persistence unit.
 * <p>
 * Distance (D3): a bounding box over the partial index {@code complex_catalog_visible_point_idx} first, then the
 * haversine great-circle distance in SQL. The box is bound as {@code numeric}, like the columns, so the index applies.
 */
public final class SqlComplexSearchCatalog implements NearbyComplexCatalog, ZoneComplexCatalog, ZoneSuggestionCatalog {

    /** Mean radius of the Earth (IUGG), in kilometers. */
    private static final double EARTH_MEAN_RADIUS_KM = 6371.0088;
    private static final int DISTANCE_DECIMALS = 2;
    /**
     * Escape character of the LIKE patterns, as declared by {@code ESCAPE '!'} in the statements. Not a backslash, which
     * the parameter parser of Hibernate could take for the escape of the closing quote.
     */
    private static final String LIKE_ESCAPE = "!";
    /** What must be escaped to match the text literally: the LIKE wildcards and the escape character. */
    private static final Pattern LIKE_WILDCARDS = Pattern.compile("[!%_]");

    private static final String CARD_COLUMNS = """
            c.subdomain, c.display_name AS name, c.address, ci.name AS city_name, z.name AS zone_name,
            c.min_price_cents, c.max_price_cents, c.cover_photo_url
            """;
    private static final String VISIBLE_WITH_LOCATION = """
            FROM {h-schema}complex_catalog c
            JOIN {h-schema}location_zone z ON z.id = c.zone_id
            JOIN {h-schema}location_city ci ON ci.id = z.city_id
            WHERE c.visible
            """;
    private static final String DISTANCE_KM = """
            2 * :earthRadiusKm * asin(least(1.0, sqrt(
                power(sin(radians(c.latitude - :latitude) / 2), 2)
                + cos(radians(:latitude)) * cos(radians(c.latitude))
                  * power(sin(radians(c.longitude - :longitude) / 2), 2))))
            """;
    private static final String WITHIN_BOX = """
            AND c.latitude BETWEEN :minLatitude AND :maxLatitude
            AND c.longitude BETWEEN :minLongitude AND :maxLongitude
            """;
    private static final String NEARBY = "SELECT " + CARD_COLUMNS + ", " + DISTANCE_KM + " AS distance_km "
            + VISIBLE_WITH_LOCATION + WITHIN_BOX;
    private static final String COUNT_WITHIN = "SELECT count(*) FROM (" + NEARBY + ") nearby "
            + "WHERE nearby.distance_km <= :radiusKm";
    private static final String PAGE_WITHIN = "SELECT nearby.* FROM (" + NEARBY + ") nearby "
            + "WHERE nearby.distance_km <= :radiusKm ORDER BY nearby.distance_km, nearby.subdomain";

    private static final String COUNT_IN_ZONE = "SELECT count(*) " + VISIBLE_WITH_LOCATION + "AND c.zone_id = :zoneId";
    private static final String PAGE_IN_ZONE = "SELECT " + CARD_COLUMNS + VISIBLE_WITH_LOCATION
            + "AND c.zone_id = :zoneId ORDER BY c.display_name, c.subdomain";
    private static final String OFFERED_ZONE = """
            SELECT count(*)
            FROM {h-schema}location_zone z
            JOIN {h-schema}location_city ci ON ci.id = z.city_id
            WHERE z.id = :zoneId AND z.active AND ci.active
            """;

    private static final String SUGGESTIONS = """
            SELECT z.id AS zone_id, ci.id AS city_id, z.name AS zone_name, ci.name AS city_name
            FROM {h-schema}location_zone z
            JOIN {h-schema}location_city ci ON ci.id = z.city_id
            WHERE z.active AND ci.active
              AND (z.search_name LIKE :contains ESCAPE '!' OR ci.search_name LIKE :contains ESCAPE '!')
              AND EXISTS (SELECT 1 FROM {h-schema}complex_catalog c WHERE c.zone_id = z.id AND c.visible)
            ORDER BY
              CASE WHEN z.search_name LIKE :prefix ESCAPE '!' OR ci.search_name LIKE :prefix ESCAPE '!'
                   THEN 0 ELSE 1 END,
              z.search_name, ci.search_name, z.id
            """;

    private final EntityManager global;

    /** {@code global} must be an entity manager of the global persistence unit. */
    public SqlComplexSearchCatalog(EntityManager global) {
        this.global = global;
    }

    @Override
    public long countVisibleWithin(SearchPoint center, int radiusKm) {
        return countOf(around(global.createNativeQuery(COUNT_WITHIN), center, radiusKm));
    }

    @Override
    public List<NearbyCard> visibleWithin(SearchPoint center, int radiusKm, ResultPage page) {
        Query query = around(global.createNativeQuery(PAGE_WITHIN, Tuple.class), center, radiusKm);
        return tuples(query, page).stream()
                .map(row -> new NearbyCard(cardOf(row), distanceOf(row)))
                .toList();
    }

    @Override
    public boolean isOfferedZone(UUID zoneId) {
        return countOf(global.createNativeQuery(OFFERED_ZONE).setParameter("zoneId", zoneId)) > 0;
    }

    @Override
    public long countVisibleInZone(UUID zoneId) {
        return countOf(global.createNativeQuery(COUNT_IN_ZONE).setParameter("zoneId", zoneId));
    }

    @Override
    public List<CatalogCard> visibleInZone(UUID zoneId, ResultPage page) {
        Query query = global.createNativeQuery(PAGE_IN_ZONE, Tuple.class).setParameter("zoneId", zoneId);
        return tuples(query, page).stream().map(SqlComplexSearchCatalog::cardOf).toList();
    }

    @Override
    public List<ZoneSuggestion> suggest(String normalizedText, int limit) {
        String literal = LIKE_WILDCARDS.matcher(normalizedText)
                .replaceAll(match -> Matcher.quoteReplacement(LIKE_ESCAPE + match.group()));
        @SuppressWarnings("unchecked")
        List<Tuple> rows = global.createNativeQuery(SUGGESTIONS, Tuple.class)
                .setParameter("contains", "%" + literal + "%")
                .setParameter("prefix", literal + "%")
                .setMaxResults(limit)
                .getResultList();
        return rows.stream()
                .map(row -> new ZoneSuggestion(row.get("zone_id", UUID.class), row.get("city_id", UUID.class),
                        row.get("zone_name", String.class), row.get("city_name", String.class)))
                .toList();
    }

    private static Query around(Query query, SearchPoint center, int radiusKm) {
        BoundingBox box = BoundingBox.around(center, radiusKm);
        return query.setParameter("earthRadiusKm", EARTH_MEAN_RADIUS_KM)
                .setParameter("latitude", center.latitude())
                .setParameter("longitude", center.longitude())
                .setParameter("minLatitude", BigDecimal.valueOf(box.minLatitude()))
                .setParameter("maxLatitude", BigDecimal.valueOf(box.maxLatitude()))
                .setParameter("minLongitude", BigDecimal.valueOf(box.minLongitude()))
                .setParameter("maxLongitude", BigDecimal.valueOf(box.maxLongitude()))
                .setParameter("radiusKm", (double) radiusKm);
    }

    private static long countOf(Query query) {
        return ((Number) query.getSingleResult()).longValue();
    }

    @SuppressWarnings("unchecked")
    private static List<Tuple> tuples(Query query, ResultPage page) {
        return query.setFirstResult(Math.toIntExact(page.offset())).setMaxResults(page.size()).getResultList();
    }

    private static CatalogCard cardOf(Tuple row) {
        String coverPhoto = row.get("cover_photo_url", String.class);
        return new CatalogCard(row.get("subdomain", String.class), row.get("name", String.class),
                row.get("address", String.class), row.get("city_name", String.class),
                row.get("zone_name", String.class), longOrNull(row.get("min_price_cents")),
                longOrNull(row.get("max_price_cents")), coverPhoto == null ? null : URI.create(coverPhoto));
    }

    private static BigDecimal distanceOf(Tuple row) {
        double km = ((Number) row.get("distance_km")).doubleValue();
        return BigDecimal.valueOf(km).setScale(DISTANCE_DECIMALS, RoundingMode.HALF_UP);
    }

    private static Long longOrNull(Object value) {
        return value == null ? null : ((Number) value).longValue();
    }
}
