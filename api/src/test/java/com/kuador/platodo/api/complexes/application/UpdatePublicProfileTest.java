package com.kuador.platodo.api.complexes.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Duration;
import java.time.LocalTime;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.kuador.platodo.api.complexes.application.port.out.PublicProfiles.LocationName;
import com.kuador.platodo.api.complexes.domain.OpeningHours;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.GeoPoint;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.HourlyPriceRange;
import com.kuador.platodo.api.complexes.domain.photo.PhotoFormat;
import com.kuador.platodo.api.complexes.domain.profile.InvalidProfileException;
import com.kuador.platodo.api.complexes.domain.profile.MissingProfileItem;
import com.kuador.platodo.api.complexes.support.PublicProfileFakes;
import com.kuador.platodo.api.complexes.support.PublicProfileFakes.StubLocationCatalog;
import com.kuador.platodo.api.complexes.support.StubResolvedComplex;

/** Criteria 8, 9 and 16 of PLATODO-97 for the data and location of the profile. */
class UpdatePublicProfileTest {

    private static final GeoPoint POINT = new GeoPoint(new BigDecimal("-0.176500"), new BigDecimal("-78.480200"));
    private static final OpeningHours EVENINGS = new OpeningHours(LocalTime.of(18, 0), LocalTime.of(22, 0));

    private final PublicProfileUseCases useCases = new PublicProfileUseCases();
    private final UpdatePublicProfile update = useCases.updatePublicProfile();

    @Test
    void theOwnerSavesPointCityAndZoneAndTheSnapshotIsPublishedInTheTransaction_criteria8And16() {
        useCases.courts.addCourt("Cancha 1", 2500L, Duration.ofHours(1), EVENINGS);
        useCases.courts.addCourt("Cancha 2", 4000L, Duration.ofHours(1), EVENINGS);
        useCases.courts.addCourt("Cancha 3", null, Duration.ofHours(1), EVENINGS);

        PublicProfileView view = update.update(commandIn(StubLocationCatalog.QUITO, StubLocationCatalog.INAQUITO));

        assertThat(view.city()).isEqualTo(StubLocationCatalog.QUITO);
        assertThat(view.zone()).isEqualTo(StubLocationCatalog.INAQUITO);
        assertThat(view.location()).isEqualTo(POINT);
        assertThat(useCases.events.publishedOutsideATransaction()).isFalse();
        assertThat(useCases.transactions.committed()).isEqualTo(1);
        PublicProfileChanged changed = useCases.events.last();
        assertThat(changed.tenantId()).isEqualTo(PublicProfileFakes.TENANT);
        assertThat(changed.subdomain()).isEqualTo(PublicProfileFakes.SUBDOMAIN);
        assertThat(changed.name()).isEqualTo("Canchas El Sol");
        assertThat(changed.location()).isEqualTo(POINT);
        assertThat(changed.cityId()).isEqualTo(StubLocationCatalog.QUITO.id());
        assertThat(changed.zoneId()).isEqualTo(StubLocationCatalog.INAQUITO.id());
        assertThat(changed.hourlyPrices()).isEqualTo(new HourlyPriceRange(2500, 4000));
        assertThat(changed.occurredAt()).isEqualTo(PublicProfileUseCases.NOW);
    }

    @Test
    void withoutAPhotoTheProfileIsIncompleteAndSaysSo_criterion9() {
        PublicProfileView view = update.update(commandIn(StubLocationCatalog.QUITO, StubLocationCatalog.INAQUITO));

        assertThat(view.missing()).containsExactly(MissingProfileItem.PHOTO);
        assertThat(view.visibleInSearch()).isFalse();
        assertThat(useCases.events.last().complete()).isFalse();
        assertThat(useCases.events.last().coverPhotoUrl()).isNull();
    }

    @Test
    void withAPhotoTheProfileIsCompleteAndVisibleWhileTheComplexIsActive() {
        UUID photo = UUID.randomUUID();
        useCases.records.add(photo, PhotoFormat.JPEG, PublicProfileUseCases.NOW);

        PublicProfileView view = update.update(commandIn(StubLocationCatalog.QUITO, StubLocationCatalog.INAQUITO));

        assertThat(view.complete()).isTrue();
        assertThat(view.visibleInSearch()).isTrue();
        assertThat(useCases.events.last().complete()).isTrue();
        assertThat(useCases.events.last().coverPhotoUrl()).isEqualTo(URI.create(
                "https://canchas-el-sol.playtodoo.test/api/v1/public/complex/photos/" + photo));

        useCases.complex.deactivate();
        assertThat(useCases.getPublicProfile().profile().visibleInSearch()).isFalse();
    }

    @Test
    void aZoneOfAnotherCityAnInactiveZoneOrAnUnknownOneIsRejectedAndNothingIsSaved() {
        LocationName unknown = new LocationName(UUID.randomUUID(), "Desconocida");

        for (LocationName[] cityAndZone : new LocationName[][] {
            {StubLocationCatalog.QUITO, StubLocationCatalog.TARQUI},
            {StubLocationCatalog.QUITO, StubLocationCatalog.INACTIVE_ZONE},
            {StubLocationCatalog.QUITO, unknown}}) {
            assertThatThrownBy(() -> update.update(commandIn(cityAndZone[0], cityAndZone[1])))
                    .isInstanceOf(LocationInvalidException.class);
        }
        assertThat(useCases.profiles.find()).isEmpty();
        assertThat(useCases.events.published()).isEmpty();
    }

    @Test
    void aBlankNameIsRejectedBeforeAnythingIsSaved() {
        UpdatePublicProfile.Command blankName = new UpdatePublicProfile.Command(" ", "Av. Amazonas", null, POINT,
                StubLocationCatalog.QUITO.id(), StubLocationCatalog.INAQUITO.id());

        assertThatThrownBy(() -> update.update(blankName)).isInstanceOf(InvalidProfileException.class);
        assertThat(useCases.events.published()).isEmpty();
    }

    @Test
    void onlyTheOwnerEditsTheProfileAndOnlyOwnerOrAdminReadIt() {
        useCases.editors.actAs("ADMIN");
        assertThatThrownBy(() -> update.update(commandIn(StubLocationCatalog.QUITO, StubLocationCatalog.INAQUITO)))
                .isInstanceOf(ProfileEditorForbiddenException.class);
        assertThat(useCases.getPublicProfile().profile().name()).isEqualTo(StubResolvedComplex.DISPLAY_NAME);

        useCases.editors.actAs("STAFF");
        assertThatThrownBy(() -> useCases.getPublicProfile().profile())
                .isInstanceOf(ProfileEditorForbiddenException.class);

        useCases.editors.actAs(null);
        assertThatThrownBy(() -> useCases.getPublicProfile().profile())
                .isInstanceOf(ProfileEditorNotAuthenticatedException.class);
        assertThat(useCases.events.published()).isEmpty();
    }

    @Test
    void beforeTheFirstSaveTheProfileShowsTheRegistrationNameAndEverythingElseMissing() {
        PublicProfileView view = useCases.getPublicProfile().profile();

        assertThat(view.name()).isEqualTo(StubResolvedComplex.DISPLAY_NAME);
        assertThat(view.missing()).containsExactly(MissingProfileItem.ADDRESS, MissingProfileItem.LOCATION_POINT,
                MissingProfileItem.ZONE, MissingProfileItem.PHOTO);
    }

    private static UpdatePublicProfile.Command commandIn(LocationName city, LocationName zone) {
        return new UpdatePublicProfile.Command("Canchas El Sol", "Av. Amazonas N34-120 y Av. Atahualpa", "El Batán",
                POINT, city.id(), zone.id());
    }
}
