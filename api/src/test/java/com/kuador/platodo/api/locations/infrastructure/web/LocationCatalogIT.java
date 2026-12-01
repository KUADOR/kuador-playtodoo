package com.kuador.platodo.api.locations.infrastructure.web;

import static com.kuador.platodo.api.support.TenantHostRequests.onHost;
import static com.kuador.platodo.api.support.TestTenants.FLYWAY_INITIALIZER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.DependsOn;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.kuador.platodo.api.support.TenantDatabase;
import com.kuador.platodo.api.support.TestAccounts;
import com.kuador.platodo.api.support.TestTenants;
import com.kuador.platodo.api.tenancy.application.port.in.TenantId;
import com.kuador.platodo.api.tenancy.infrastructure.persistence.TenantMigrations;

import tools.jackson.databind.json.JsonMapper;

/**
 * {@code contracts/locations.openapi.yaml} over HTTP with the real host resolution, token filter and PostgreSQL:
 * public chained lists without session, and the administration of the catalog by Kuador with
 * {@code LOCATION_CATALOG_MANAGE} (D19, D20, D23), audited in {@code location_change}. Every city a test creates has a
 * unique name and no DPA code, so it never collides with the INEC load (V15) nor with other tests.
 */
@SpringBootTest
@Import(LocationCatalogIT.ProvisionedTenant.class)
@AutoConfigureMockMvc
@ContextConfiguration(initializers = TenantDatabase.SpringConnection.class)
class LocationCatalogIT {

    private static final String PUBLIC_CITIES = "/api/v1/public/locations/cities";
    private static final String CITIES = "/api/v1/locations/cities";
    private static final String ZONES = "/api/v1/locations/zones";
    private static final String PLATFORM_LOGIN = "/api/v1/auth/platform/login";
    private static final String QUITO_DPA = "1701";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @Autowired
    private MockMvc mvc;

    private UUID superAdminId;
    private String superAdminToken;
    private String operatorToken;

    @BeforeEach
    void logIn() throws Exception {
        String superAdminEmail = TestAccounts.uniqueEmail("locations-admin");
        superAdminId = TestAccounts.platformOwner(superAdminEmail);
        superAdminToken = logIn(superAdminEmail);
        String operatorEmail = TestAccounts.uniqueEmail("locations-operator");
        TestAccounts.operator(operatorEmail);
        operatorToken = logIn(operatorEmail);
    }

    /** Chained lists of app: active cities, then the active zones of one, without session. */
    @Test
    void thePublicListsOfferTheActiveCitiesAndZonesOfTheInecLoad() throws Exception {
        UUID quito = cityIdByDpaCode(QUITO_DPA);

        publicRequest(get(PUBLIC_CITIES))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Quito')].id").value(hasItem(quito.toString())));
        publicRequest(get(PUBLIC_CITIES + "/" + quito + "/zones"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.name == 'Iñaquito')].type").value(hasItem("URBAN")))
                .andExpect(jsonPath("$[?(@.name == 'Calderón')].type").value(hasItem("RURAL")));
    }

    @Test
    void anUnknownCityHasNoPublicZones() throws Exception {
        publicRequest(get(PUBLIC_CITIES + "/" + UUID.randomUUID() + "/zones"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CITY_NOT_FOUND"));
    }

    /** CA19: a change by Kuador shows up at once in the public lists, because they read the global schema. */
    @Test
    void aDeactivatedCityLeavesThePublicListsAndIsAudited() throws Exception {
        String name = uniqueName("Ciudad");
        UUID city = createCity(name);

        publicRequest(get(PUBLIC_CITIES)).andExpect(jsonPath("$[*].id").value(hasItem(city.toString())));

        asSuperAdmin(put(CITIES + "/" + city).contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "%s", "active": false}
                """.formatted(name)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        publicRequest(get(PUBLIC_CITIES)).andExpect(jsonPath("$[*].id").value(not(hasItem(city.toString()))));
        publicRequest(get(PUBLIC_CITIES + "/" + city + "/zones"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CITY_NOT_FOUND"));
        asSuperAdmin(get(CITIES).param("active", "false"))
                .andExpect(jsonPath("$[*].id").value(hasItem(city.toString())));
        assertThat(auditOf(city)).containsExactly(
                Map.of("action", "CREATED", "name_after", name, "active_after", true),
                Map.of("action", "UPDATED", "name_before", name, "active_before", true, "name_after", name,
                        "active_after", false));
    }

    @Test
    void aChangeThatChangesNothingIsNotAudited() throws Exception {
        String name = uniqueName("Ciudad");
        UUID city = createCity(name);

        asSuperAdmin(put(CITIES + "/" + city).contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "  %s ", "active": true}
                """.formatted(name)))
                .andExpect(status().isOk());

        assertThat(auditOf(city)).hasSize(1);
    }

    /** A city is created active, without DPA code when Kuador has none. */
    @Test
    void theSuperAdminCreatesACity() throws Exception {
        String name = uniqueName("Ciudad");

        asSuperAdmin(post(CITIES).contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "%s", "countryCode": "EC"}
                """.formatted(name)))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, startsWith(CITIES + "/")))
                .andExpect(jsonPath("$.name").value(name))
                .andExpect(jsonPath("$.countryCode").value("EC"))
                .andExpect(jsonPath("$.dpaCode").value(nullValue()))
                .andExpect(jsonPath("$.active").value(true));
    }

    @Test
    void aNameIsUniqueInTheCountryIgnoringCaseAndAccents() throws Exception {
        asSuperAdmin(post(CITIES).contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "QUÍTO", "countryCode": "EC"}
                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LOCATION_NAME_TAKEN"));
    }

    @Test
    void aDpaCodeIsAssignedOnce() throws Exception {
        asSuperAdmin(post(CITIES).contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "%s", "countryCode": "EC", "dpaCode": "%s"}
                """.formatted(uniqueName("Ciudad"), QUITO_DPA)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DPA_CODE_TAKEN"));
    }

    @Test
    void anInvalidBodyIsRejected() throws Exception {
        asSuperAdmin(post(CITIES).contentType(MediaType.APPLICATION_JSON).content("""
                {"name": " ", "countryCode": "EC"}
                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        asSuperAdmin(post(CITIES).contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "Bogotá", "countryCode": "CO"}
                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        asSuperAdmin(post(ZONES).contentType(MediaType.APPLICATION_JSON).content("""
                {"cityId": "%s", "name": "Zona", "type": "SUBURBAN"}
                """.formatted(cityIdByDpaCode(QUITO_DPA))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        asSuperAdmin(put(CITIES + "/" + cityIdByDpaCode(QUITO_DPA)).contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "Quito"}
                        """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    /** D20: a zone is deactivated, never deleted; it leaves the public list and is audited. */
    @Test
    void zonesAreAddedRenamedAndDeactivated() throws Exception {
        UUID city = createCity(uniqueName("Ciudad"));
        String zoneJson = asSuperAdmin(post(ZONES).contentType(MediaType.APPLICATION_JSON).content("""
                {"cityId": "%s", "name": "La Floresta", "type": "URBAN"}
                """.formatted(city)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.cityId").value(city.toString()))
                .andExpect(jsonPath("$.type").value("URBAN"))
                .andExpect(jsonPath("$.active").value(true))
                .andReturn().getResponse().getContentAsString();
        UUID zone = UUID.fromString(JSON.readTree(zoneJson).get("id").asString());

        asSuperAdmin(post(ZONES).contentType(MediaType.APPLICATION_JSON).content("""
                {"cityId": "%s", "name": "la  floresta", "type": "RURAL"}
                """.formatted(city)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("LOCATION_NAME_TAKEN"));
        asSuperAdmin(put(ZONES + "/" + zone).contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "Floresta", "active": false}
                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Floresta"))
                .andExpect(jsonPath("$.type").value("URBAN"))
                .andExpect(jsonPath("$.active").value(false));

        publicRequest(get(PUBLIC_CITIES + "/" + city + "/zones")).andExpect(jsonPath("$").isEmpty());
        asSuperAdmin(get(ZONES).param("cityId", city.toString()))
                .andExpect(jsonPath("$[0].name").value("Floresta"))
                .andExpect(jsonPath("$[0].active").value(false));
        assertThat(auditOf(zone)).hasSize(2);
    }

    @Test
    void aZoneNeedsAnExistingCity() throws Exception {
        asSuperAdmin(post(ZONES).contentType(MediaType.APPLICATION_JSON).content("""
                {"cityId": "%s", "name": "Zona", "type": "RURAL"}
                """.formatted(UUID.randomUUID())))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CITY_NOT_FOUND"));
        asSuperAdmin(put(ZONES + "/" + UUID.randomUUID()).contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "Zona", "active": true}
                """))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ZONE_NOT_FOUND"));
    }

    /** D23: an operator needs LOCATION_CATALOG_MANAGE; without a token there is no administration. */
    @Test
    void theAdministrationNeedsTheCapability() throws Exception {
        onGlobalHost(get(CITIES), operatorToken)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CAPABILITY_REVOKED"));
        onGlobalHost(post(CITIES).contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "%s", "countryCode": "EC"}
                """.formatted(uniqueName("Ciudad"))), operatorToken)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("CAPABILITY_REVOKED"));
        mvc.perform(get(CITIES).with(onHost(TestTenants.GLOBAL_HOST)))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
    }

    /** The catalog holds no data of a complex: it is only served on the global host. */
    @Test
    void aTenantHostDoesNotServeTheCatalog() throws Exception {
        mvc.perform(get(PUBLIC_CITIES).with(onHost(TestTenants.hostOf(TestTenants.A))))
                .andExpect(status().isNotFound());
    }

    private UUID createCity(String name) throws Exception {
        String body = asSuperAdmin(post(CITIES).contentType(MediaType.APPLICATION_JSON).content("""
                {"name": "%s", "countryCode": "EC"}
                """.formatted(name)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return UUID.fromString(JSON.readTree(body).get("id").asString());
    }

    private List<Map<String, Object>> auditOf(UUID locationId) {
        return TenantDatabase.admin().sql("""
                        SELECT action, name_before, active_before, name_after, active_after
                        FROM global.location_change WHERE location_id = :id AND changed_by = :by ORDER BY changed_at
                        """)
                .param("id", locationId)
                .param("by", superAdminId)
                .query().listOfRows().stream()
                .map(row -> {
                    Map<String, Object> present = new LinkedHashMap<>();
                    row.forEach((column, value) -> {
                        if (value != null) {
                            present.put(column, value);
                        }
                    });
                    return present;
                })
                .toList();
    }

    private static UUID cityIdByDpaCode(String dpaCode) {
        return TenantDatabase.admin().sql("SELECT id FROM global.location_city WHERE dpa_code = :code")
                .param("code", dpaCode).query(UUID.class).single();
    }

    private static String uniqueName(String prefix) {
        return prefix + " " + UUID.randomUUID().toString().substring(0, 8);
    }

    private ResultActions publicRequest(MockHttpServletRequestBuilder request) throws Exception {
        return mvc.perform(request.with(onHost(TestTenants.GLOBAL_HOST)));
    }

    private ResultActions asSuperAdmin(MockHttpServletRequestBuilder request) throws Exception {
        return onGlobalHost(request, superAdminToken);
    }

    private ResultActions onGlobalHost(MockHttpServletRequestBuilder request, String token) throws Exception {
        return mvc.perform(request.with(onHost(TestTenants.GLOBAL_HOST))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private String logIn(String email) throws Exception {
        String response = mvc.perform(post(PLATFORM_LOGIN).with(onHost(TestTenants.GLOBAL_HOST))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email": "%s", "password": "%s"}
                                """.formatted(email, TestAccounts.PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JSON.readTree(response).get("accessToken").asString();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ProvisionedTenant {

        @Bean
        @DependsOn(FLYWAY_INITIALIZER)
        TenantId provisionedTenant(TenantMigrations migrations) {
            return TestTenants.provision(migrations, TestTenants.A);
        }
    }
}
