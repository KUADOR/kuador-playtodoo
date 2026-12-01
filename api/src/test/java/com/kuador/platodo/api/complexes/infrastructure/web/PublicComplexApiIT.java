package com.kuador.platodo.api.complexes.infrastructure.web;

import static com.kuador.platodo.api.support.TenantHostRequests.onHost;
import static com.kuador.platodo.api.support.TestTenants.FLYWAY_INITIALIZER;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.OffsetDateTime;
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
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import com.kuador.platodo.api.bookings.domain.Booking;
import com.kuador.platodo.api.bookings.domain.TimePeriod;
import com.kuador.platodo.api.bookings.infrastructure.persistence.PostgresBookingRepository;
import com.kuador.platodo.api.bookings.support.MutableClock;
import com.kuador.platodo.api.complexes.application.port.out.PublicPhotos.PhotoContent;
import com.kuador.platodo.api.complexes.application.port.out.PublicProfiles.LocationName;
import com.kuador.platodo.api.complexes.application.port.out.PublicProfiles.PublicProfile;
import com.kuador.platodo.api.complexes.domain.OpeningHours;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.GeoPoint;
import com.kuador.platodo.api.complexes.support.StubPublicCourts;
import com.kuador.platodo.api.complexes.support.StubPublicPhotos;
import com.kuador.platodo.api.complexes.support.StubPublicProfiles;
import com.kuador.platodo.api.support.TenantDatabase;
import com.kuador.platodo.api.support.TenantHostRequests;
import com.kuador.platodo.api.support.TestAccounts;
import com.kuador.platodo.api.support.TestTenants;
import com.kuador.platodo.api.tenancy.application.port.in.TenantId;
import com.kuador.platodo.api.tenancy.application.port.in.TenantScope;
import com.kuador.platodo.api.tenancy.infrastructure.persistence.ScopedTenantDataSource;
import com.kuador.platodo.api.tenancy.infrastructure.persistence.TenantMigrations;

import tools.jackson.databind.json.JsonMapper;

/**
 * «Public complex» operations of contracts/public-complexes.openapi.yaml over HTTP, without a session, with the real
 * tenant resolution, PostgreSQL bookings and test doubles for courts (another task provides them), profile and photos.
 * Covers criteria 12, 14, 15 and 17 of PLATODO-97 and the answer of a complex that is not active.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ContextConfiguration(initializers = TenantDatabase.SpringConnection.class)
class PublicComplexApiIT {

    private static final TenantId COMPLEX_A = new TenantId("0c142000-0000-4000-8000-00000000000a");
    private static final TenantId COMPLEX_B = new TenantId("0c142000-0000-4000-8000-00000000000b");
    private static final TenantId SUSPENDED = new TenantId("0c142000-0000-4000-8000-00000000000c");

    /** Thursday 13:00 in Guayaquil. */
    private static final Instant NOW = Instant.parse("2026-12-03T18:00:00Z");
    private static final String FRIDAY = "2026-12-04";
    private static final Duration ONE_HOUR = Duration.ofHours(1);
    private static final OpeningHours SIX_TO_TEN_PM = new OpeningHours(LocalTime.of(18, 0), LocalTime.of(22, 0));
    private static final String PROBLEM_JSON = MediaType.APPLICATION_PROBLEM_JSON_VALUE;
    private static final String SESSION_HEADER = "X-Support-Session";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @TestConfiguration(proxyBeanMethods = false)
    static class Doubles {

        /** Requests go to the host of complex A unless they name another one. */
        @Bean
        @DependsOn(FLYWAY_INITIALIZER)
        TenantHostRequests tenantHost(TenantMigrations migrations) {
            TestTenants.provision(migrations, COMPLEX_B);
            TestTenants.provision(migrations, SUSPENDED);
            return new TenantHostRequests(TestTenants.provision(migrations, COMPLEX_A));
        }

        @Bean
        StubPublicCourts publicCourts() {
            return new StubPublicCourts();
        }

        /** Replaces the stored profile and photos of PLATODO-143, which {@code PublicProfileApiIT} covers. */
        @Bean
        @Primary
        StubPublicProfiles publicProfiles() {
            return new StubPublicProfiles();
        }

        /** Replaces the stored profile and photos of PLATODO-143, which {@code PublicProfileApiIT} covers. */
        @Bean
        @Primary
        StubPublicPhotos publicPhotos() {
            return new StubPublicPhotos();
        }

        @Bean
        MutableClock clock() {
            return new MutableClock(NOW);
        }
    }

    @Autowired
    private MockMvc mvc;
    @Autowired
    private StubPublicCourts courts;
    @Autowired
    private StubPublicProfiles profiles;
    @Autowired
    private StubPublicPhotos photos;
    @Autowired
    private MutableClock clock;
    @Autowired
    private ScopedTenantDataSource tenantData;

    private PostgresBookingRepository bookings;
    private UUID court;

    @BeforeEach
    void setUp() {
        clock.setTo(NOW);
        courts.clear();
        profiles.clear();
        photos.clear();
        bookings = new PostgresBookingRepository(JdbcClient.create(tenantData));
        court = courts.addCourt(COMPLEX_A, "Cancha 1", 2500L, ONE_HOUR, SIX_TO_TEN_PM);
    }

    @Test
    void theDetailShowsProfilePhotosOnTheHostOfTheComplexAndCourtsWithTheirPrice_criterion12() throws Exception {
        UUID cover = photos.store(COMPLEX_A, new PhotoContent(new byte[] {1}, "image/jpeg"));
        UUID second = photos.store(COMPLEX_A, new PhotoContent(new byte[] {2}, "image/png"));
        LocationName quito = new LocationName(UUID.randomUUID(), "Quito");
        LocationName inaquito = new LocationName(UUID.randomUUID(), "Iñaquito");
        profiles.save(COMPLEX_A, new PublicProfile("Canchas El Sol", "Av. Amazonas N34-120", "El Batán",
                new GeoPoint(new BigDecimal("-0.176500"), new BigDecimal("-78.480200")), quito, inaquito,
                List.of(cover, second)));
        courts.addCourt(COMPLEX_A, "Cancha 0 (sintética)", null, ONE_HOUR, SIX_TO_TEN_PM);
        String photoBase = "http://" + TestTenants.hostOf(COMPLEX_A) + "/api/v1/public/complex/photos/";

        mvc.perform(get("/api/v1/public/complex"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Canchas El Sol"))
                .andExpect(jsonPath("$.address").value("Av. Amazonas N34-120"))
                .andExpect(jsonPath("$.neighborhood").value("El Batán"))
                .andExpect(jsonPath("$.city.name").value("Quito"))
                .andExpect(jsonPath("$.zone.id").value(inaquito.id().toString()))
                .andExpect(jsonPath("$.latitude").value(-0.1765))
                .andExpect(jsonPath("$.longitude").value(-78.4802))
                .andExpect(jsonPath("$.timeZone").value("America/Guayaquil"))
                .andExpect(jsonPath("$.photos[0].id").value(cover.toString()))
                .andExpect(jsonPath("$.photos[0].url").value(photoBase + cover))
                .andExpect(jsonPath("$.photos[0].cover").value(true))
                .andExpect(jsonPath("$.photos[1].cover").value(false))
                .andExpect(jsonPath("$.courts[0].name").value("Cancha 0 (sintética)"))
                .andExpect(jsonPath("$.courts[0].pricePerHourCents").isEmpty())
                .andExpect(jsonPath("$.courts[1].id").value(court.toString()))
                .andExpect(jsonPath("$.courts[1].pricePerHourCents").value(2500))
                .andExpect(jsonPath("$.courts[1].currency").value("USD"));
    }

    @Test
    void withoutAProfileTheDetailShowsTheRegistrationNameAndNullLocation() throws Exception {
        mvc.perform(get("/api/v1/public/complex").with(onHost(TestTenants.hostOf(COMPLEX_B))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value(TestTenants.DISPLAY_NAME))
                .andExpect(jsonPath("$.address").isEmpty())
                .andExpect(jsonPath("$.city").isEmpty())
                .andExpect(jsonPath("$.latitude").isEmpty())
                .andExpect(jsonPath("$.photos").isEmpty())
                .andExpect(jsonPath("$.courts").isEmpty());
    }

    @Test
    void servesAPhotoOfTheComplexWithItsTypeAndCache() throws Exception {
        UUID photo = photos.store(COMPLEX_A, new PhotoContent(new byte[] {7, 8, 9}, "image/webp"));

        mvc.perform(get("/api/v1/public/complex/photos/{photoId}", photo))
                .andExpect(status().isOk())
                .andExpect(content().contentType("image/webp"))
                .andExpect(content().bytes(new byte[] {7, 8, 9}))
                .andExpect(header().string(HttpHeaders.CACHE_CONTROL, "max-age=86400, public"));
    }

    @Test
    void offersHourlySlotsInGuayaquilTimeWithoutASession_criterion12() throws Exception {
        availabilityOn(FRIDAY)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.courtId").value(court.toString()))
                .andExpect(jsonPath("$.date").value(FRIDAY))
                .andExpect(jsonPath("$.timeZone").value("America/Guayaquil"))
                .andExpect(jsonPath("$.slotMinutes").value(60))
                .andExpect(jsonPath("$.slots.length()").value(4))
                .andExpect(jsonPath("$.slots[0].start").value("2026-12-04T18:00:00-05:00"))
                .andExpect(jsonPath("$.slots[0].end").value("2026-12-04T19:00:00-05:00"))
                .andExpect(jsonPath("$.slots[*].status").value(everyItem(is("FREE"))));
    }

    @Test
    void reservationsAndBlocksAreOccupiedWhileCancelledOrOverdueOnesAreFree_criteria14And15() throws Exception {
        inComplex(COMPLEX_A, () -> {
            bookings.add(Booking.pendingReservation(UUID.randomUUID(), court, slotAt("18:00"), UUID.randomUUID(), NOW));
            bookings.add(Booking.block(UUID.randomUUID(), court, slotAt("19:00"), "Mantenimiento", UUID.randomUUID(),
                    NOW));
            Booking cancelled = Booking.pendingReservation(UUID.randomUUID(), court, slotAt("20:00"),
                    UUID.randomUUID(), NOW);
            bookings.add(cancelled);
            bookings.cancelIfActive(cancelled.id(), UUID.randomUUID(), NOW);
        });

        availabilityOn(FRIDAY)
                .andExpect(jsonPath("$.slots[0].status").value("OCCUPIED"))
                .andExpect(jsonPath("$.slots[1].status").value("OCCUPIED"))
                .andExpect(jsonPath("$.slots[2].status").value("FREE"))
                .andExpect(jsonPath("$.slots[3].status").value("FREE"));

        clock.advance(Booking.PENDING_HOLD);

        availabilityOn(FRIDAY)
                .andExpect(jsonPath("$.slots[0].status").value("FREE"))
                .andExpect(jsonPath("$.slots[1].status").value("OCCUPIED"));
    }

    @Test
    void slotsThatAlreadyStartedAreNotOfferedAndAPastDateHasNone() throws Exception {
        clock.setTo(OffsetDateTime.parse("2026-12-04T19:30:00-05:00").toInstant());

        availabilityOn(FRIDAY)
                .andExpect(jsonPath("$.slots.length()").value(2))
                .andExpect(jsonPath("$.slots[0].start").value("2026-12-04T20:00:00-05:00"));
        availabilityOn("2026-12-03").andExpect(status().isOk()).andExpect(jsonPath("$.slots").isEmpty());
    }

    @Test
    void theAvailabilityOfAComplexNeverReadsTheBookingsOfAnother_criterion17() throws Exception {
        courts.addCourt(COMPLEX_B, court, "Cancha 1", 2500L, ONE_HOUR, SIX_TO_TEN_PM);
        inComplex(COMPLEX_B, () -> bookings.add(Booking.block(UUID.randomUUID(), court, slotAt("18:00"), "Torneo",
                UUID.randomUUID(), NOW)));

        availabilityOn(FRIDAY).andExpect(jsonPath("$.slots[0].status").value("FREE"));
        mvc.perform(availabilityRequest(FRIDAY).with(onHost(TestTenants.hostOf(COMPLEX_B))))
                .andExpect(jsonPath("$.slots[0].status").value("OCCUPIED"));
    }

    @Test
    void aCourtOrPhotoOfAnotherComplexIsNotFoundOnThisHost_criterion17() throws Exception {
        UUID courtOfB = courts.addCourt(COMPLEX_B, "Cancha B", 3000L, ONE_HOUR, SIX_TO_TEN_PM);
        UUID photoOfB = photos.store(COMPLEX_B, new PhotoContent(new byte[] {1}, "image/jpeg"));

        mvc.perform(get("/api/v1/public/courts/{courtId}/availability", courtOfB).param("date", FRIDAY))
                .andExpect(status().isNotFound())
                .andExpect(content().contentType(PROBLEM_JSON))
                .andExpect(jsonPath("$.code").value("COURT_NOT_FOUND"));
        mvc.perform(get("/api/v1/public/complex/photos/{photoId}", photoOfB))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("PHOTO_NOT_FOUND"));
        mvc.perform(get("/api/v1/public/complex"))
                .andExpect(jsonPath("$.courts[*].name").value(not(hasItem("Cancha B"))));
    }

    @Test
    void aMissingOrMalformedDateOrCourtIsAnInvalidRequest() throws Exception {
        mvc.perform(get("/api/v1/public/courts/{courtId}/availability", court))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        availabilityOn("04-12-2026")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
        mvc.perform(get("/api/v1/public/courts/not-a-court/availability").param("date", FRIDAY))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_REQUEST"));
    }

    @Test
    void anUnknownSubdomainAnswersTenantNotFound() throws Exception {
        mvc.perform(get("/api/v1/public/complex").with(onHost("no-such-complex." + TestTenants.ROOT_DOMAIN)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("TENANT_NOT_FOUND"));
    }

    @Test
    void aSuspendedComplexAnswersAsTheTenantState() throws Exception {
        setStatus(SUSPENDED, "SUSPENDED");
        String expected = tenantStateOf(SUSPENDED, null, null);

        for (MockHttpServletRequestBuilder request : publicRequestsOf(SUSPENDED)) {
            mvc.perform(request)
                    .andExpect(status().isForbidden())
                    .andExpect(content().json(expected));
        }
    }

    @Test
    void kuadorSupportOnASuspendedComplexAlsoGetsTheAnswerOfTheTenantState() throws Exception {
        setStatus(SUSPENDED, "SUSPENDED");
        String superAdminEmail = TestAccounts.uniqueEmail("super-admin");
        TestAccounts.platformOwner(superAdminEmail);
        String token = logIn(superAdminEmail);
        String sessionId = openSupportSession(SUSPENDED, token);
        String expected = tenantStateOf(SUSPENDED, token, sessionId);

        for (MockHttpServletRequestBuilder request : publicRequestsOf(SUSPENDED)) {
            mvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token).header(SESSION_HEADER, sessionId))
                    .andExpect(status().isForbidden())
                    .andExpect(content().json(expected));
        }
    }

    private ResultActions availabilityOn(String date) throws Exception {
        return mvc.perform(availabilityRequest(date));
    }

    private MockHttpServletRequestBuilder availabilityRequest(String date) {
        return get("/api/v1/public/courts/{courtId}/availability", court).param("date", date);
    }

    private List<MockHttpServletRequestBuilder> publicRequestsOf(TenantId tenant) {
        String host = TestTenants.hostOf(tenant);
        return List.of(
                get("/api/v1/public/complex").with(onHost(host)),
                get("/api/v1/public/complex/photos/{photoId}", UUID.randomUUID()).with(onHost(host)),
                get("/api/v1/public/courts/{courtId}/availability", UUID.randomUUID()).param("date", FRIDAY)
                        .with(onHost(host)));
    }

    private String tenantStateOf(TenantId tenant, String token, String sessionId) throws Exception {
        MockHttpServletRequestBuilder request = get("/api/v1/tenant").with(onHost(TestTenants.hostOf(tenant)));
        if (token != null) {
            request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token).header(SESSION_HEADER, sessionId);
        }
        return mvc.perform(request)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("TENANT_UNAVAILABLE"))
                .andReturn().getResponse().getContentAsString();
    }

    private String logIn(String email) throws Exception {
        String response = mvc.perform(post("/api/v1/auth/platform/login").with(onHost(TestTenants.GLOBAL_HOST))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("email", email, "password", TestAccounts.PASSWORD))))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JSON.readTree(response).get("accessToken").asString();
    }

    private String openSupportSession(TenantId tenant, String token) throws Exception {
        String response = mvc.perform(post("/api/v1/platform/complexes/" + tenant.value() + "/support-sessions")
                        .with(onHost(TestTenants.GLOBAL_HOST))
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(JSON.writeValueAsString(Map.of("reason", "Revisión del detalle público, ticket 42"))))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return JSON.readTree(response).get("sessionId").asString();
    }

    private static void inComplex(TenantId tenant, Runnable work) {
        TenantScope.run(tenant, work);
    }

    /** A one-hour slot of Friday 2026-12-04 starting at {@code localTime} in Guayaquil. */
    private static TimePeriod slotAt(String localTime) {
        Instant start = OffsetDateTime.parse(FRIDAY + "T" + localTime + ":00-05:00").toInstant();
        return new TimePeriod(start, start.plus(ONE_HOUR));
    }

    private static void setStatus(TenantId tenant, String status) {
        TenantDatabase.admin().sql("UPDATE global.tenant SET status = :status WHERE id = :id::uuid")
                .param("status", status)
                .param("id", tenant.value())
                .update();
    }
}
