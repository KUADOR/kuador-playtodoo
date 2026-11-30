package com.kuador.platodo.api.locations.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ContextConfiguration;

import com.kuador.platodo.api.locations.domain.LocationSearchText;
import com.kuador.platodo.api.support.TenantDatabase;

/**
 * D24: the initial load of the catalog (migration V15) from the INEC DPA 2026 v2 runs with the global migrations and
 * leaves every canton and parish, urban and rural, with its DPA code. Rows without DPA code are the ones tests add.
 */
@SpringBootTest
@ContextConfiguration(initializers = TenantDatabase.SpringConnection.class)
class LocationCatalogLoadIT {

    private static final int INEC_CANTONS = 223;
    private static final int INEC_URBAN_ZONES = 433;
    private static final int INEC_RURAL_ZONES = 825;

    @Test
    void everyCantonIsAnActiveCityOfEcuador() {
        Map<String, Object> cities = TenantDatabase.admin().sql("""
                        SELECT count(*) AS total, count(*) FILTER (WHERE active AND country_code = 'EC') AS valid
                        FROM global.location_city WHERE dpa_code IS NOT NULL
                        """)
                .query().singleRow();

        assertThat(cities).containsEntry("total", (long) INEC_CANTONS).containsEntry("valid", (long) INEC_CANTONS);
    }

    @Test
    void everyParishIsAnActiveZoneOfItsCanton() {
        Map<String, Object> zones = TenantDatabase.admin().sql("""
                        SELECT count(*) FILTER (WHERE z.type = 'URBAN') AS urban,
                               count(*) FILTER (WHERE z.type = 'RURAL') AS rural,
                               count(*) FILTER (WHERE NOT z.active OR left(z.dpa_code, 4) <> c.dpa_code) AS invalid
                        FROM global.location_zone z JOIN global.location_city c ON c.id = z.city_id
                        WHERE z.dpa_code IS NOT NULL
                        """)
                .query().singleRow();

        assertThat(zones).containsEntry("urban", (long) INEC_URBAN_ZONES)
                .containsEntry("rural", (long) INEC_RURAL_ZONES)
                .containsEntry("invalid", 0L);
    }

    /** The example of the Equipo Kuador: «Iñaquito, Quito»; the cabecera Quito is the sum of its urban parishes. */
    @Test
    void quitoHasItsUrbanAndRuralParishesButNotItsCabecera() {
        List<Map<String, Object>> quito = TenantDatabase.admin().sql("""
                        SELECT z.name, z.type, z.dpa_code FROM global.location_zone z
                        JOIN global.location_city c ON c.id = z.city_id
                        WHERE c.dpa_code = '1701' AND c.name = 'Quito' AND z.dpa_code IN ('170112', '170155', '170150')
                        ORDER BY z.dpa_code
                        """)
                .query().listOfRows();

        assertThat(quito).containsExactly(
                Map.of("name", "Iñaquito", "type", "URBAN", "dpa_code", "170112"),
                Map.of("name", "Calderón", "type", "RURAL", "dpa_code", "170155"));
    }

    /** Suggestions and uniqueness work only if the load stored the same search form the api computes. */
    @Test
    void theLoadedSearchNamesMatchTheNormalizationOfTheApi() {
        List<Map<String, Object>> names = TenantDatabase.admin().sql("""
                        SELECT name, search_name FROM global.location_city WHERE dpa_code IS NOT NULL
                        UNION ALL
                        SELECT name, search_name FROM global.location_zone WHERE dpa_code IS NOT NULL
                        """)
                .query().listOfRows();

        assertThat(names).hasSize(INEC_CANTONS + INEC_URBAN_ZONES + INEC_RURAL_ZONES)
                .allSatisfy(row -> assertThat(row.get("search_name"))
                        .isEqualTo(LocationSearchText.normalize((String) row.get("name"))));
    }
}
