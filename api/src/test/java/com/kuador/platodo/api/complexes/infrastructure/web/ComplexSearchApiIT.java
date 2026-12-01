package com.kuador.platodo.api.complexes.infrastructure.web;

import static com.kuador.platodo.api.support.TenantHostRequests.onHost;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.empty;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.lessThanOrEqualTo;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.kuador.platodo.api.locations.domain.LocationSearchText;
import com.kuador.platodo.api.support.TenantDatabase;
import com.kuador.platodo.api.support.TestTenants;
import com.kuador.platodo.api.tenancy.application.port.in.TenantId;

/**
 * Search of complexes over HTTP on the global host, without session, with the real host resolution and PostgreSQL
 * (PLATODO-141; criteria 1 to 5 of PLATODO-97). Each test seeds its own complexes in the global catalog around a random
 * point far from any other test data, and its own city and zones with unique names, so totals are exact.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ContextConfiguration(initializers = TenantDatabase.SpringConnection.class)
class ComplexSearchApiIT {

    private static final String NEARBY = "/api/v1/public/complexes/nearby";
    private static final String BY_ZONE = "/api/v1/public/complexes/by-zone";
    private static final String SUGGESTIONS = "/api/v1/public/locations/zones/suggestions";
    /** Kilometers per degree along a meridian on the sphere of the distance (mean radius 6371.0088 km). */
    private static final double KM_PER_DEGREE = 6371.0088 * Math.PI / 180;
    private static final int COORDINATE_SCALE = 6;
    private static final long MIN_PRICE = 2500;
    private static final long MAX_PRICE = 4000;

    @Autowired
    private MockMvc mvc;

    private double centerLatitude;
    private double centerLongitude;
    private String token;
    private UUID city;
    private String cityName;

    @BeforeEach
    void seedPlaceOfTheTest() {
        ThreadLocalRandom random = ThreadLocalRandom.current();
        centerLatitude = -45 + random.nextDouble(-5, 5);
        centerLongitude = -120 + random.nextDouble(-20, 20);
        token = uniqueToken();
        cityName = "Ciudad " + uniqueToken();
        city = insertCity(cityName, true);
    }

    /** Criterion 1: within 10 km, ordered by ascending distance, from the global catalog. */
    @Test
    void tenComplexesWithinTenKmAreListedByDistanceWithoutWidening() throws Exception {
        UUID zone = insertZone(city, "Zona " + token, true);
        SortedMap<Double, String> byDistance = new TreeMap<>();
        for (double km : new double[] {9.5, 0.4, 3, 7.25, 1.2, 5, 8, 2, 6, 4}) {
            byDistance.put(km, visibleComplexAt(zone, km));
        }
        visibleComplexAt(zone, 12);

        nearby().andExpect(status().isOk())
                .andExpect(jsonPath("$.radiusKm").value(10))
                .andExpect(jsonPath("$.radiusExpanded").value(false))
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(20))
                .andExpect(jsonPath("$.total").value(10))
                .andExpect(jsonPath("$.complexes[*].subdomain").value(contains(byDistance.values().toArray())))
                .andExpect(jsonPath("$.complexes[0].distanceKm").value(0.4))
                .andExpect(jsonPath("$.complexes[0].cityName").value(cityName))
                .andExpect(jsonPath("$.complexes[0].zoneName").value("Zona " + token))
                .andExpect(jsonPath("$.complexes[0].minPricePerHourCents").value(MIN_PRICE))
                .andExpect(jsonPath("$.complexes[0].maxPricePerHourCents").value(MAX_PRICE))
                .andExpect(jsonPath("$.complexes[0].currency").value("USD"))
                .andExpect(jsonPath("$.complexes[0].coverPhotoUrl").value(coverPhotoOf(byDistance.get(0.4))));
    }

    /** Criterion 2: fewer than 10 within 10 km widen to 15 km, and nothing farther than 15 km is listed. */
    @Test
    void fewerThanTenWithinTenKmWidenToFifteenKm() throws Exception {
        UUID zone = insertZone(city, "Zona " + token, true);
        String near = visibleComplexAt(zone, 2);
        String widened = visibleComplexAt(zone, 14.5);
        visibleComplexAt(zone, 15.5);

        nearby().andExpect(status().isOk())
                .andExpect(jsonPath("$.radiusKm").value(15))
                .andExpect(jsonPath("$.radiusExpanded").value(true))
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.complexes[*].subdomain").value(contains(near, widened)))
                .andExpect(jsonPath("$.complexes[*].distanceKm").value(everyItem(lessThanOrEqualTo(15.0))));
    }

    @Test
    void noComplexNearbyIsAnEmptyWidenedPage() throws Exception {
        nearby().andExpect(status().isOk())
                .andExpect(jsonPath("$.radiusKm").value(15))
                .andExpect(jsonPath("$.radiusExpanded").value(true))
                .andExpect(jsonPath("$.total").value(0))
                .andExpect(jsonPath("$.complexes").value(empty()));
    }

    /** A complex without a price yet is listed with null prices («Precio no disponible»). */
    @Test
    void aComplexWithoutPricesIsListedWithNullPrices() throws Exception {
        UUID zone = insertZone(city, "Zona " + token, true);
        String subdomain = complexAt(zone, 1, true, true, false);

        nearby().andExpect(jsonPath("$.complexes[0].subdomain").value(subdomain))
                .andExpect(jsonPath("$.complexes[0].minPricePerHourCents").value(nullValue()))
                .andExpect(jsonPath("$.complexes[0].maxPricePerHourCents").value(nullValue()));
    }

    @Test
    void pagesFollowTheDistanceOrder() throws Exception {
        UUID zone = insertZone(city, "Zona " + token, true);
        List<String> byDistance = new ArrayList<>();
        for (double km : new double[] {1, 2, 3, 4, 5}) {
            byDistance.add(visibleComplexAt(zone, km));
        }

        nearby(get(NEARBY).param("page", "1").param("size", "2"))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.total").value(5))
                .andExpect(jsonPath("$.complexes[*].subdomain").value(contains(byDistance.get(2), byDistance.get(3))));
    }

    /** Criterion 3 and D13: a suspended complex or an incomplete profile never shows up, by distance nor by zone. */
    @Test
    void suspendedOrIncompleteComplexesAreNotListed() throws Exception {
        UUID zone = insertZone(city, "Zona " + token, true);
        String visible = visibleComplexAt(zone, 1);
        complexAt(zone, 2, false, true, true);
        complexAt(zone, 3, true, false, true);

        nearby().andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.complexes[*].subdomain").value(contains(visible)));
        global(get(BY_ZONE).param("zoneId", zone.toString()))
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.complexes[*].subdomain").value(contains(visible)));
    }

    /** Criterion 3: the zone of a suspended complex alone is not suggested. */
    @Test
    void aZoneWhoseOnlyComplexIsSuspendedIsNotSuggested() throws Exception {
        UUID zone = insertZone(city, token + " Suspendida", true);
        complexAt(zone, 1, false, true, true);

        suggest(token).andExpect(status().isOk()).andExpect(jsonPath("$.suggestions").value(empty()));
    }

    /** Criterion 4: the complexes of the zone picked from the suggestions, ordered by name, without distance. */
    @Test
    void theComplexesOfAZoneAreListedByName() throws Exception {
        UUID zone = insertZone(city, "Zona " + token, true);
        String second = complexNamed(zone, "Zeta Fútbol");
        String first = complexNamed(zone, "Alfa Canchas");
        complexNamed(insertZone(city, "Otra " + token, true), "Beta Otra Zona");

        global(get(BY_ZONE).param("zoneId", zone.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(2))
                .andExpect(jsonPath("$.complexes[*].subdomain").value(contains(first, second)))
                .andExpect(jsonPath("$.complexes[0].name").value("Alfa Canchas"))
                .andExpect(jsonPath("$.complexes[0].zoneName").value("Zona " + token))
                .andExpect(jsonPath("$.complexes[0].currency").value("USD"))
                .andExpect(jsonPath("$.complexes[0].distanceKm").doesNotExist());
    }

    @Test
    void anUnknownOrInactiveZoneIsNotFound() throws Exception {
        UUID inactiveZone = insertZone(city, "Inactiva " + token, false);
        UUID inactiveCity = insertCity("Ciudad inactiva " + token, false);
        UUID zoneOfInactiveCity = insertZone(inactiveCity, "Zona " + token, true);

        for (UUID zone : List.of(UUID.randomUUID(), inactiveZone, zoneOfInactiveCity)) {
            global(get(BY_ZONE).param("zoneId", zone.toString()))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("ZONE_NOT_FOUND"));
        }
    }

    /** Criterion 4 and D6: prefix matches first, accents and case ignored, only zones with visible complexes. */
    @Test
    void suggestionsMatchTheNormalizedNameWithPrefixesFirst() throws Exception {
        UUID contained = insertZone(city, "Señorío " + token, true);
        UUID prefixB = insertZone(city, token + " Norte", true);
        UUID prefixA = insertZone(city, token + " Centro", true);
        UUID withoutComplex = insertZone(city, token + " Vacía", true);
        UUID inactive = insertZone(city, token + " Cerrada", false);
        for (UUID zone : List.of(contained, prefixB, prefixA, inactive)) {
            visibleComplexAt(zone, 1);
        }

        suggest(token.toUpperCase())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestions[*].zoneId").value(contains(
                        prefixA.toString(), prefixB.toString(), contained.toString())))
                .andExpect(jsonPath("$.suggestions[0].cityId").value(city.toString()))
                .andExpect(jsonPath("$.suggestions[0].label").value(token + " Centro, " + cityName))
                .andExpect(jsonPath("$.suggestions[*].zoneId").value(not(hasItem(withoutComplex.toString()))));
        suggest("senorio " + token)
                .andExpect(jsonPath("$.suggestions[*].zoneId").value(contains(contained.toString())));
    }

    @Test
    void suggestionsMatchTheCityNameAndAreAtMostEight() throws Exception {
        for (int index = 0; index < 9; index++) {
            visibleComplexAt(insertZone(city, "Zona " + index, true), 1);
        }

        suggest(cityName.substring("Ciudad ".length()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.suggestions").value(hasSize(8)));
    }

    /** Criterion 5: no match is an empty list, and wildcards are text, never a free search. */
    @Test
    void noMatchIsAnEmptyListAndWildcardsAreLiteral() throws Exception {
        visibleComplexAt(insertZone(city, "Zona " + token, true), 1);

        suggest("zz" + uniqueToken()).andExpect(status().isOk()).andExpect(jsonPath("$.suggestions").value(empty()));
        suggest("%%").andExpect(status().isOk()).andExpect(jsonPath("$.suggestions").value(empty()));
        suggest("__").andExpect(status().isOk()).andExpect(jsonPath("$.suggestions").value(empty()));
    }

    @Test
    void invalidParametersAreRejected() throws Exception {
        List<MockHttpServletRequestBuilder> invalid = List.of(
                get(NEARBY).param("lat", "91").param("lon", "0"),
                get(NEARBY).param("lat", "0").param("lon", "-180.5"),
                get(NEARBY).param("lat", "0"),
                get(NEARBY).param("lat", "north").param("lon", "0"),
                get(NEARBY).param("lat", "0").param("lon", "0").param("size", "51"),
                get(NEARBY).param("lat", "0").param("lon", "0").param("page", "-1"),
                get(BY_ZONE).param("zoneId", "not-a-zone"),
                get(BY_ZONE),
                get(SUGGESTIONS).param("text", " a "),
                get(SUGGESTIONS));
        for (MockHttpServletRequestBuilder request : invalid) {
            global(request).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        }
    }

    /** The search belongs to the global host: a complex host does not serve it. */
    @Test
    void theSearchIsNotServedOnTheHostOfAComplex() throws Exception {
        String host = TestTenants.hostOf(registeredTenant());
        mvc.perform(get(NEARBY).param("lat", "0").param("lon", "0").with(onHost(host)))
                .andExpect(status().isNotFound());
        mvc.perform(get(BY_ZONE).param("zoneId", UUID.randomUUID().toString()).with(onHost(host)))
                .andExpect(status().isNotFound());
    }

    private ResultActions nearby() throws Exception {
        return nearby(get(NEARBY));
    }

    private ResultActions nearby(MockHttpServletRequestBuilder request) throws Exception {
        return global(request.param("lat", String.valueOf(centerLatitude))
                .param("lon", String.valueOf(centerLongitude)));
    }

    private ResultActions suggest(String text) throws Exception {
        return global(get(SUGGESTIONS).param("text", text));
    }

    private ResultActions global(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(onHost(TestTenants.GLOBAL_HOST)));
    }

    private String visibleComplexAt(UUID zone, double km) {
        return complexAt(zone, km, true, true, true);
    }

    private String complexNamed(UUID zone, String name) {
        String subdomain = visibleComplexAt(zone, 1);
        TenantDatabase.admin().sql("UPDATE global.complex_catalog SET display_name = :name WHERE subdomain = :subdomain")
                .param("name", name).param("subdomain", subdomain).update();
        return subdomain;
    }

    /** A complex due north of the center of the test, at {@code km} along the meridian. */
    private String complexAt(UUID zone, double km, boolean active, boolean complete, boolean priced) {
        TenantId tenant = registeredTenant();
        String subdomain = TestTenants.subdomainOf(tenant);
        TenantDatabase.admin().sql("""
                        INSERT INTO global.complex_catalog (tenant_id, subdomain, display_name, address, latitude,
                            longitude, city_id, zone_id, min_price_cents, max_price_cents, cover_photo_url,
                            profile_complete, active, profile_changed_at, updated_at)
                        VALUES (:tenant::uuid, :subdomain, :name, 'Av. Amazonas N34-120', :latitude, :longitude,
                            (SELECT city_id FROM global.location_zone WHERE id = :zone), :zone, :minPrice, :maxPrice,
                            :cover, :complete, :active, :at, :at)
                        """)
                .param("tenant", tenant.value())
                .param("subdomain", subdomain)
                .param("name", "Complejo " + subdomain)
                .param("latitude", coordinate(centerLatitude + km / KM_PER_DEGREE))
                .param("longitude", coordinate(centerLongitude))
                .param("zone", zone)
                .param("minPrice", priced ? MIN_PRICE : null)
                .param("maxPrice", priced ? MAX_PRICE : null)
                .param("cover", coverPhotoOf(subdomain))
                .param("complete", complete)
                .param("active", active)
                .param("at", Timestamp.from(Instant.now()))
                .update();
        return subdomain;
    }

    /**
     * A tenant row for the foreign key of the catalog. The search reads the {@code active} column of the catalog, never
     * the tenant, so it stays PROVISIONING: no startup migration tries to create its schema.
     */
    private static TenantId registeredTenant() {
        TenantId tenant = new TenantId(UUID.randomUUID().toString());
        TestTenants.register(tenant, "PROVISIONING");
        return tenant;
    }

    private static UUID insertCity(String name, boolean active) {
        UUID id = UUID.randomUUID();
        TenantDatabase.admin().sql("""
                        INSERT INTO global.location_city (id, name, search_name, country_code, active)
                        VALUES (:id, :name, :searchName, 'EC', :active)
                        """)
                .param("id", id).param("name", name).param("searchName", LocationSearchText.normalize(name))
                .param("active", active).update();
        return id;
    }

    private static UUID insertZone(UUID city, String name, boolean active) {
        UUID id = UUID.randomUUID();
        TenantDatabase.admin().sql("""
                        INSERT INTO global.location_zone (id, city_id, name, search_name, type, active)
                        VALUES (:id, :city, :name, :searchName, 'URBAN', :active)
                        """)
                .param("id", id).param("city", city).param("name", name)
                .param("searchName", LocationSearchText.normalize(name)).param("active", active).update();
        return id;
    }

    private static String coverPhotoOf(String subdomain) {
        return "https://" + subdomain + ".playtodoo.com/api/v1/public/complex/photos/" + UUID.nameUUIDFromBytes(
                subdomain.getBytes(StandardCharsets.UTF_8));
    }

    private static BigDecimal coordinate(double degrees) {
        return BigDecimal.valueOf(degrees).setScale(COORDINATE_SCALE, RoundingMode.HALF_UP);
    }

    /** Letters only, so it is its own normalized form and matches no INEC name. */
    private static String uniqueToken() {
        return "kq" + IntStream.range(0, 8)
                .mapToObj(index -> String.valueOf((char) ('a' + ThreadLocalRandom.current().nextInt(26))))
                .reduce("", String::concat);
    }
}
