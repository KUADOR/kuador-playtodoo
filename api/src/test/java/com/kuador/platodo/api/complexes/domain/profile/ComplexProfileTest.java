package com.kuador.platodo.api.complexes.domain.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.GeoPoint;

/** The public data the owner saves (criterion 8 of PLATODO-97) and what a profile lacks (criterion 9). */
class ComplexProfileTest {

    private static final GeoPoint POINT = new GeoPoint(new BigDecimal("-0.1765"), new BigDecimal("-78.4802"));
    private static final UUID CITY = UUID.randomUUID();
    private static final UUID ZONE = UUID.randomUUID();

    @Test
    void keepsTrimmedTextAndThePointWithSixDecimals() {
        ComplexProfile profile = new ComplexProfile("  Canchas El Sol ", " Av. Amazonas N34-120 ", "  ",
                new GeoPoint(new BigDecimal("-0.17650049"), new BigDecimal("-78.4802")), CITY, ZONE);

        assertThat(profile.name()).isEqualTo("Canchas El Sol");
        assertThat(profile.address()).isEqualTo("Av. Amazonas N34-120");
        assertThat(profile.neighborhood()).isNull();
        assertThat(profile.location().latitude()).isEqualByComparingTo("-0.176500");
        assertThat(profile.location().latitude().scale()).isEqualTo(6);
    }

    @Test
    void rejectsABlankOrTooLongField() {
        assertThatThrownBy(() -> new ComplexProfile(" ", "Av. Amazonas", null, POINT, CITY, ZONE))
                .isInstanceOf(InvalidProfileException.class).hasMessageContaining("`name`");
        assertThatThrownBy(() -> new ComplexProfile("Canchas", "a".repeat(201), null, POINT, CITY, ZONE))
                .isInstanceOf(InvalidProfileException.class).hasMessageContaining("`address`");
        assertThatThrownBy(() -> new ComplexProfile("Canchas", "Av. Amazonas", "b".repeat(81), POINT, CITY, ZONE))
                .isInstanceOf(InvalidProfileException.class).hasMessageContaining("`neighborhood`");
        assertThatThrownBy(() -> new ComplexProfile("Canchas", "Av. Amazonas", null, POINT, CITY, null))
                .isInstanceOf(InvalidProfileException.class).hasMessageContaining("`zoneId`");
    }

    @Test
    void aProfileIsCompleteWithNameAddressPointZoneAndAPhoto() {
        assertThat(MissingProfileItem.of("Canchas", "Av. Amazonas", POINT, ZONE, true)).isEmpty();
        assertThat(MissingProfileItem.of("Canchas", null, null, null, false)).containsExactly(
                MissingProfileItem.ADDRESS, MissingProfileItem.LOCATION_POINT, MissingProfileItem.ZONE,
                MissingProfileItem.PHOTO);
        assertThat(MissingProfileItem.of(" ", "Av. Amazonas", POINT, ZONE, true))
                .containsExactly(MissingProfileItem.NAME);
    }
}
