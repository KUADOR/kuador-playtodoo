package com.kuador.platodo.api.complexes.infrastructure.web;

import static com.kuador.platodo.api.support.TenantHostRequests.onHost;
import static com.kuador.platodo.api.support.TestTenants.FLYWAY_INITIALIZER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.DependsOn;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.kuador.platodo.api.complexes.domain.photo.PhotoFile;
import com.kuador.platodo.api.support.TenantDatabase;
import com.kuador.platodo.api.support.TenantHostRequests;
import com.kuador.platodo.api.support.TestAccounts;
import com.kuador.platodo.api.support.TestTenants;
import com.kuador.platodo.api.tenancy.application.port.in.TenantId;
import com.kuador.platodo.api.tenancy.infrastructure.persistence.TenantMigrations;

import tools.jackson.databind.json.JsonMapper;

/**
 * «Public profile» operations of contracts/public-complexes.openapi.yaml over HTTP, with real tenant resolution,
 * access tokens, PostgreSQL, the location catalog of V15 and the photo volume in a temporary directory. Covers criteria
 * 8 to 11 and 16 of PLATODO-97: the global catalog shows each change once its request committed.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ContextConfiguration(initializers = TenantDatabase.SpringConnection.class)
class PublicProfileApiIT {

    private static final TenantId COMPLEX_A = new TenantId("0c143000-0000-4000-8000-0000000000a2");
    private static final TenantId COMPLEX_B = new TenantId("0c143000-0000-4000-8000-0000000000b2");
    private static final String PROFILE = "/api/v1/public-profile";
    private static final String PHOTOS = PROFILE + "/photos";
    private static final String PROBLEM_JSON = MediaType.APPLICATION_PROBLEM_JSON_VALUE;
    private static final byte[] JPEG = {(byte) 0xFF, (byte) 0xD8, (byte) 0xFF, (byte) 0xE0, 1, 2, 3};
    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 4, 5};
    private static final String BEARER = "Bearer ";
    private static final JsonMapper JSON = JsonMapper.builder().build();
    private static final Path PHOTO_VOLUME = temporaryDirectory();

    @DynamicPropertySource
    static void photoVolume(DynamicPropertyRegistry properties) {
        properties.add("playtodoo.photos.storage-path", PHOTO_VOLUME::toString);
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class Hosts {

        /** Requests go to the host of complex A unless they name another one. */
        @Bean
        @DependsOn(FLYWAY_INITIALIZER)
        TenantHostRequests tenantHost(TenantMigrations migrations) {
            TestTenants.provision(migrations, COMPLEX_B);
            return new TenantHostRequests(TestTenants.provision(migrations, COMPLEX_A));
        }
    }

    @Autowired
    private MockMvc mvc;

    private UUID quito;
    private UUID inaquito;
    private String owner;

    @BeforeEach
    void startWithoutProfilePhotosNorCatalogRow() throws Exception {
        for (TenantId complex : new TenantId[] {COMPLEX_A, COMPLEX_B}) {
            String schema = TestTenants.schemaOf(complex);
            TenantDatabase.admin().sql("DELETE FROM \"%s\".complex_profile".formatted(schema)).update();
            TenantDatabase.admin().sql("DELETE FROM \"%s\".complex_photo".formatted(schema)).update();
            TenantDatabase.admin().sql("DELETE FROM global.complex_catalog WHERE tenant_id = :id::uuid")
                    .param("id", complex.value()).update();
            deleteStoredPhotosOf(complex);
        }
        quito = idOf("location_city", "1701");
        inaquito = idOf("location_zone", "170112");
        owner = staffToken(COMPLEX_A, "OWNER");
    }

    @Test
    void theOwnerSavesPointCityAndZoneAndTheCatalogHasThemAfterTheCommit_criteria8And16() throws Exception {
        saveProfile(owner, "Canchas El Sol", inaquito)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Canchas El Sol"))
                .andExpect(jsonPath("$.city.id").value(quito.toString()))
                .andExpect(jsonPath("$.city.name").value("Quito"))
                .andExpect(jsonPath("$.zone.id").value(inaquito.toString()))
                .andExpect(jsonPath("$.latitude").value(-0.1765))
                .andExpect(jsonPath("$.complete").value(false))
                .andExpect(jsonPath("$.missing[0]").value("PHOTO"))
                .andExpect(jsonPath("$.visibleInSearch").value(false));

        assertThat(catalogRowOf(COMPLEX_A)).containsAllEntriesOf(Map.of(
                "display_name", "Canchas El Sol",
                "address", "Av. Amazonas N34-120 y Av. Atahualpa",
                "latitude", new BigDecimal("-0.176500"),
                "longitude", new BigDecimal("-78.480200"),
                "city_id", quito,
                "zone_id", inaquito,
                "profile_complete", false));

        saveProfile(owner, "Canchas El Sol Norte", inaquito).andExpect(status().isOk());
        assertThat(catalogRowOf(COMPLEX_A)).containsEntry("display_name", "Canchas El Sol Norte");
    }

    @Test
    void withAPhotoTheProfileIsCompleteVisibleAndItsCoverIsServedPublicly_criteria9And16() throws Exception {
        saveProfile(owner, "Canchas El Sol", inaquito).andExpect(status().isOk());

        UUID cover = idIn(upload(owner, JPEG)
                .andExpect(status().isCreated())
                .andExpect(header().exists(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.cover").value(true))
                .andReturn().getResponse().getContentAsString());

        mvc.perform(withToken(get(PROFILE), owner))
                .andExpect(jsonPath("$.complete").value(true))
                .andExpect(jsonPath("$.missing").isEmpty())
                .andExpect(jsonPath("$.visibleInSearch").value(true));
        assertThat(catalogRowOf(COMPLEX_A)).containsEntry("profile_complete", true);
        assertThat((String) catalogRowOf(COMPLEX_A).get("cover_photo_url"))
                .endsWith("/api/v1/public/complex/photos/" + cover);

        mvc.perform(get("/api/v1/public/complex/photos/{photoId}", cover))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/jpeg"))
                .andExpect(content().bytes(JPEG));
        mvc.perform(get("/api/v1/public/complex"))
                .andExpect(jsonPath("$.name").value("Canchas El Sol"))
                .andExpect(jsonPath("$.zone.name").value("Iñaquito"))
                .andExpect(jsonPath("$.photos[0].id").value(cover.toString()));
    }

    @Test
    void aFileThatIsNotAnImageOrIsOver5MbIsRejectedAndNotStored_criterion11() throws Exception {
        upload(owner, "%PDF-1.7 renamed.jpg".getBytes())
                .andExpect(status().isUnprocessableContent())
                .andExpect(content().contentType(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("PHOTO_TYPE_NOT_ALLOWED"));
        upload(owner, Arrays.copyOf(JPEG, (int) PhotoFile.MAX_BYTES + 1))
                .andExpect(status().isContentTooLarge())
                .andExpect(jsonPath("$.code").value("PHOTO_TOO_LARGE"));

        mvc.perform(withToken(get(PHOTOS), owner))
                .andExpect(jsonPath("$.photos").isEmpty())
                .andExpect(jsonPath("$.minPhotos").value(1))
                .andExpect(jsonPath("$.maxPhotos").value(5));
        assertThat(filesOf(COMPLEX_A)).isZero();
    }

    @Test
    void aComplexKeepsFrom1To5Photos_criterion10() throws Exception {
        UUID first = idIn(upload(owner, JPEG).andReturn().getResponse().getContentAsString());
        mvc.perform(withToken(delete(PHOTOS + "/{photoId}", first), owner))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PHOTO_MINIMUM_REQUIRED"));

        for (int photo = 2; photo <= 5; photo++) {
            upload(owner, PNG).andExpect(status().isCreated()).andExpect(jsonPath("$.cover").value(false));
        }
        upload(owner, PNG)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("PHOTO_LIMIT_REACHED"));
        assertThat(filesOf(COMPLEX_A)).isEqualTo(5);

        mvc.perform(withToken(delete(PHOTOS + "/{photoId}", first), owner)).andExpect(status().isNoContent());
        assertThat(filesOf(COMPLEX_A)).isEqualTo(4);
        mvc.perform(withToken(get(PHOTOS), owner))
                .andExpect(jsonPath("$.photos.length()").value(4))
                .andExpect(jsonPath("$.photos[0].cover").value(true));
    }

    @Test
    void theOwnerReordersAndChoosesTheCover() throws Exception {
        UUID first = idIn(upload(owner, JPEG).andReturn().getResponse().getContentAsString());
        UUID second = idIn(upload(owner, PNG).andReturn().getResponse().getContentAsString());

        mvc.perform(withToken(put(PHOTOS + "/{photoId}/cover", second), owner))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.photos[0].id").value(second.toString()))
                .andExpect(jsonPath("$.photos[0].cover").value(true))
                .andExpect(jsonPath("$.photos[1].id").value(first.toString()));
        assertThat((String) catalogRowOf(COMPLEX_A).get("cover_photo_url")).endsWith(second.toString());

        mvc.perform(withToken(put(PHOTOS + "/order"), owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"photoIds\": [\"%s\"]}".formatted(first)))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
    }

    @Test
    void aZoneOfAnotherCityABlankNameOrAMissingPointAreRejected() throws Exception {
        UUID zoneOfAnotherCity = TenantDatabase.admin()
                .sql("SELECT id FROM global.location_zone WHERE city_id <> :quito LIMIT 1")
                .param("quito", quito).query(UUID.class).single();

        saveProfile(owner, "Canchas El Sol", zoneOfAnotherCity)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("LOCATION_INVALID"));
        saveProfile(owner, " ", inaquito)
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(withToken(put(PROFILE), owner)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\": \"Canchas\", \"address\": \"Av. Amazonas\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));

        assertThat(catalogRows(COMPLEX_A)).isZero();
    }

    @Test
    void anAdministratorOnlyReadsAndStaffOrAnonymousCannot() throws Exception {
        String admin = staffToken(COMPLEX_A, "ADMIN");
        mvc.perform(withToken(get(PROFILE), admin)).andExpect(status().isOk());
        mvc.perform(withToken(get(PHOTOS), admin)).andExpect(status().isOk());
        saveProfile(admin, "Canchas El Sol", inaquito)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        upload(admin, JPEG).andExpect(status().isForbidden());

        mvc.perform(withToken(get(PROFILE), staffToken(COMPLEX_A, "STAFF")))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("FORBIDDEN"));
        mvc.perform(get(PROFILE))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHENTICATED"));
        assertThat(filesOf(COMPLEX_A)).isZero();
    }

    /** ADR-010 over HTTP: complex B neither sees nor changes what complex A saved. */
    @Test
    void complexBNeitherSeesNorChangesTheProfileOrPhotosOfComplexA() throws Exception {
        saveProfile(owner, "Canchas El Sol", inaquito).andExpect(status().isOk());
        UUID photoOfA = idIn(upload(owner, JPEG).andReturn().getResponse().getContentAsString());
        String hostOfB = TestTenants.hostOf(COMPLEX_B);
        String ownerOfB = staffToken(COMPLEX_B, "OWNER");

        mvc.perform(withToken(get(PROFILE).with(onHost(hostOfB)), ownerOfB))
                .andExpect(jsonPath("$.name").value(TestTenants.DISPLAY_NAME))
                .andExpect(jsonPath("$.zone").isEmpty());
        mvc.perform(withToken(get(PHOTOS).with(onHost(hostOfB)), ownerOfB))
                .andExpect(jsonPath("$.photos").isEmpty());
        mvc.perform(get("/api/v1/public/complex/photos/{photoId}", photoOfA).with(onHost(hostOfB)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PHOTO_NOT_FOUND"));
        mvc.perform(withToken(delete(PHOTOS + "/{photoId}", photoOfA).with(onHost(hostOfB)), ownerOfB))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PHOTO_NOT_FOUND"));

        mvc.perform(withToken(get(PHOTOS), owner)).andExpect(jsonPath("$.photos[0].id").value(photoOfA.toString()));
        assertThat(catalogRows(COMPLEX_B)).isZero();
    }

    private ResultActions saveProfile(String token, String name, UUID zone) throws Exception {
        return mvc.perform(withToken(put(PROFILE), token)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"name": "%s", "address": "Av. Amazonas N34-120 y Av. Atahualpa", "neighborhood": "El Batán",
                         "latitude": -0.1765, "longitude": -78.4802, "cityId": "%s", "zoneId": "%s"}
                        """.formatted(name, quito, zone)));
    }

    private ResultActions upload(String token, byte[] content) throws Exception {
        return mvc.perform(multipart(PHOTOS)
                .file(new MockMultipartFile("file", "foto.jpg", "image/jpeg", content))
                .header(HttpHeaders.AUTHORIZATION, BEARER + token));
    }

    private String staffToken(TenantId complex, String role) throws Exception {
        String email = TestAccounts.uniqueEmail("staff");
        TestAccounts.staff(complex, email, role);
        String login = mvc.perform(post("/api/v1/auth/staff/login").with(onHost(TestTenants.hostOf(complex)))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, TestAccounts.PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JSON.readTree(login).get("accessToken").asString();
    }

    private static MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request, String token) {
        return request.header(HttpHeaders.AUTHORIZATION, BEARER + token);
    }

    private static UUID idIn(String photoJson) {
        return UUID.fromString(JSON.readTree(photoJson).get("id").asString());
    }

    private static Map<String, Object> catalogRowOf(TenantId complex) {
        return TenantDatabase.admin().sql("SELECT * FROM global.complex_catalog WHERE tenant_id = :id::uuid")
                .param("id", complex.value())
                .query().singleRow();
    }

    private static long catalogRows(TenantId complex) {
        return TenantDatabase.admin().sql("SELECT count(*) FROM global.complex_catalog WHERE tenant_id = :id::uuid")
                .param("id", complex.value())
                .query(Long.class).single();
    }

    private static UUID idOf(String table, String dpaCode) {
        return TenantDatabase.admin().sql("SELECT id FROM global.%s WHERE dpa_code = :code".formatted(table))
                .param("code", dpaCode)
                .query(UUID.class).single();
    }

    private static long filesOf(TenantId complex) throws IOException {
        Path directory = PHOTO_VOLUME.resolve(complex.value());
        if (!Files.exists(directory)) {
            return 0;
        }
        try (Stream<Path> files = Files.list(directory)) {
            return files.count();
        }
    }

    /** The rows are deleted above; the files of earlier tests must go too, or the counts carry over. */
    private static void deleteStoredPhotosOf(TenantId complex) throws IOException {
        Path directory = PHOTO_VOLUME.resolve(complex.value());
        if (!Files.exists(directory)) {
            return;
        }
        try (Stream<Path> paths = Files.walk(directory)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.delete(path);
            }
        }
    }

    private static Path temporaryDirectory() {
        try {
            return Files.createTempDirectory("platodo-photos-it");
        } catch (IOException error) {
            throw new UncheckedIOException(error);
        }
    }
}
