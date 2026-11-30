package com.kuador.platodo.api.complexes.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.kuador.platodo.api.complexes.application.port.out.PublicCourts.PublicCourt;
import com.kuador.platodo.api.complexes.application.port.out.PublicProfiles.LocationName;
import com.kuador.platodo.api.complexes.application.port.out.PublicProfiles.PublicProfile;
import com.kuador.platodo.api.complexes.domain.ComplexDefaults;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.GeoPoint;
import com.kuador.platodo.api.complexes.support.StubPublicCourts;
import com.kuador.platodo.api.complexes.support.StubPublicProfiles;
import com.kuador.platodo.api.complexes.support.StubResolvedComplex;

/** Public detail of the complex (criterion 12 of PLATODO-97). */
class GetPublicComplexTest {

    private static final Duration ONE_HOUR = Duration.ofHours(1);

    private final StubResolvedComplex complex = new StubResolvedComplex();
    private final StubPublicProfiles profiles = new StubPublicProfiles();
    private final StubPublicCourts courts = new StubPublicCourts();
    private final GetPublicComplex getPublicComplex = new GetPublicComplex(complex, profiles, courts);

    @Test
    void showsTheSavedProfileWithItsPhotosCoverFirst() {
        LocationName quito = new LocationName(UUID.randomUUID(), "Quito");
        LocationName inaquito = new LocationName(UUID.randomUUID(), "Iñaquito");
        GeoPoint point = new GeoPoint(new BigDecimal("-0.176500"), new BigDecimal("-78.480200"));
        List<UUID> photos = List.of(UUID.randomUUID(), UUID.randomUUID());
        profiles.save(new PublicProfile("Canchas El Sol", "Av. Amazonas N34-120", "El Batán", point, quito, inaquito,
                photos));

        PublicComplexDetail detail = getPublicComplex.detail();

        assertThat(detail.name()).isEqualTo("Canchas El Sol");
        assertThat(detail.address()).isEqualTo("Av. Amazonas N34-120");
        assertThat(detail.neighborhood()).isEqualTo("El Batán");
        assertThat(detail.city()).isEqualTo(quito);
        assertThat(detail.zone()).isEqualTo(inaquito);
        assertThat(detail.location()).isEqualTo(point);
        assertThat(detail.timeZone()).isEqualTo(ComplexDefaults.TIME_ZONE);
        assertThat(detail.photoIds()).containsExactlyElementsOf(photos);
    }

    @Test
    void withoutASavedProfileShowsTheRegistrationNameAndNothingElse() {
        PublicComplexDetail detail = getPublicComplex.detail();

        assertThat(detail.name()).isEqualTo(StubResolvedComplex.DISPLAY_NAME);
        assertThat(detail.address()).isNull();
        assertThat(detail.city()).isNull();
        assertThat(detail.zone()).isNull();
        assertThat(detail.location()).isNull();
        assertThat(detail.photoIds()).isEmpty();
    }

    @Test
    void aProfileWithoutNameShowsTheRegistrationName() {
        profiles.save(new PublicProfile(" ", null, null, null, null, null, List.of()));

        assertThat(getPublicComplex.detail().name()).isEqualTo(StubResolvedComplex.DISPLAY_NAME);
    }

    @Test
    void listsTheActiveCourtsWithTheirPriceOrderedByName() {
        courts.addCourt("Cancha 2 (sintética)", 4000L, ONE_HOUR);
        courts.addCourt("cancha 1", 2500L, ONE_HOUR);
        courts.addCourt("Cancha Ñ", null, ONE_HOUR);

        assertThat(getPublicComplex.detail().courts())
                .extracting(PublicCourt::name, PublicCourt::pricePerHourCents)
                .containsExactly(
                        tuple("cancha 1", 2500L),
                        tuple("Cancha 2 (sintética)", 4000L),
                        tuple("Cancha Ñ", null));
    }

    @Test
    void aComplexThatIsNotActiveAnswersAsUnavailable() {
        complex.deactivate();

        assertThatThrownBy(getPublicComplex::detail).isInstanceOf(ComplexUnavailableException.class);
    }
}
