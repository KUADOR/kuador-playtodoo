package com.kuador.platodo.api.complexes.domain.event;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.net.URI;
import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.GeoPoint;
import com.kuador.platodo.api.complexes.domain.event.PublicProfileChanged.HourlyPriceRange;
import com.kuador.platodo.api.tenancy.application.port.in.TenantId;

/** PLATODO-97 «Eventos»: the payload that the catalog sync trusts to compute the visibility of a complex. */
class PublicProfileChangedTest {

    private static final TenantId TENANT = new TenantId("5f1c2a3b-4d5e-4f6a-8b7c-9d0e1f2a3b4c");
    private static final GeoPoint POINT = new GeoPoint(new BigDecimal("-0.176500"), new BigDecimal("-78.480200"));
    private static final UUID CITY = UUID.fromString("0a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c4d");
    private static final UUID ZONE = UUID.fromString("1c2d3e4f-5a6b-4c7d-8e9f-0a1b2c3d4e5f");
    private static final HourlyPriceRange PRICES = new HourlyPriceRange(2_500, 4_000);
    private static final URI COVER =
            URI.create("https://canchas-el-sol.playtodoo.com/api/v1/public/complex/photos/3f2b8c1d");
    private static final Instant AT = Instant.parse("2026-12-01T14:00:00Z");

    @Test
    void aCompleteProfileCarriesEveryPublicField() {
        PublicProfileChanged changed = new PublicProfileChanged(TENANT, "canchas-el-sol", "Canchas El Sol",
                "Av. Amazonas N34-120", POINT, CITY, ZONE, PRICES, COVER, true, AT);

        assertThat(changed.complete()).isTrue();
        assertThat(changed.hourlyPrices().minCents()).isEqualTo(2_500);
    }

    @Test
    void anIncompleteProfileMayLackItsLocationPricesAndPhoto() {
        PublicProfileChanged changed = new PublicProfileChanged(TENANT, "canchas-el-sol", "Canchas El Sol",
                null, null, null, null, null, null, false, AT);

        assertThat(changed.location()).isNull();
        assertThat(changed.hourlyPrices()).isNull();
    }

    @Test
    void aProfileMissingARequiredItemCannotBeComplete() {
        assertThatThrownBy(() -> new PublicProfileChanged(TENANT, "canchas-el-sol", "Canchas El Sol",
                "Av. Amazonas N34-120", POINT, CITY, ZONE, PRICES, null, true, AT))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("complete");
    }

    @Test
    void aCompleteProfileDoesNotNeedPrices() {
        PublicProfileChanged changed = new PublicProfileChanged(TENANT, "canchas-el-sol", "Canchas El Sol",
                "Av. Amazonas N34-120", POINT, CITY, ZONE, null, COVER, true, AT);

        assertThat(changed.hourlyPrices()).isNull();
    }

    @Test
    void theTenantTheSubdomainAndTheInstantAreRequired() {
        assertThatNullPointerException().isThrownBy(() -> new PublicProfileChanged(null, "canchas-el-sol",
                "Canchas El Sol", null, null, null, null, null, null, false, AT));
        assertThatNullPointerException().isThrownBy(() -> new PublicProfileChanged(TENANT, null,
                "Canchas El Sol", null, null, null, null, null, null, false, AT));
        assertThatNullPointerException().isThrownBy(() -> new PublicProfileChanged(TENANT, "canchas-el-sol",
                "Canchas El Sol", null, null, null, null, null, null, false, null));
    }

    @Test
    void aPointOutOfRangeIsRejected() {
        assertThatThrownBy(() -> new GeoPoint(new BigDecimal("90.000001"), BigDecimal.ZERO))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new GeoPoint(BigDecimal.ZERO, new BigDecimal("-180.000001")))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void thePriceRangeGoesFromTheLowestToTheHighest() {
        assertThat(new HourlyPriceRange(3_000, 3_000).minCents()).isEqualTo(3_000);
        assertThatThrownBy(() -> new HourlyPriceRange(4_000, 2_500)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new HourlyPriceRange(-1, 2_500)).isInstanceOf(IllegalArgumentException.class);
    }
}
