package com.kuador.platodo.api.locations.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Rules of cities and zones of the catalog (contracts/locations.openapi.yaml). */
class LocationRulesTest {

    private static final UUID ID = UUID.fromString("0a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c4d");
    private static final UUID CITY = UUID.fromString("2b3c4d5e-6f7a-4b8c-9d0e-1f2a3b4c5d6e");

    @Test
    void aNewCityStartsActiveWithItsNameCleaned() {
        City city = City.create(ID, "  Santo   Domingo ", City.ECUADOR, "2301");

        assertThat(city).isEqualTo(new City(ID, "Santo Domingo", "EC", "2301", true));
        assertThat(city.searchName()).isEqualTo("santo domingo");
    }

    @Test
    void aCityWithoutDpaCodeIsAllowed() {
        assertThat(City.create(ID, "Quito", City.ECUADOR, null).dpaCode()).isNull();
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   "})
    void aNameIsRequired(String name) {
        assertThatThrownBy(() -> City.create(ID, name, City.ECUADOR, null))
                .isInstanceOf(InvalidLocationException.class);
        assertThatThrownBy(() -> Zone.create(ID, CITY, name, ZoneType.URBAN, null))
                .isInstanceOf(InvalidLocationException.class);
    }

    @Test
    void aNameHasAtMost80Characters() {
        assertThat(City.create(ID, "a".repeat(80), City.ECUADOR, null).name()).hasSize(80);
        assertThatThrownBy(() -> City.create(ID, "a".repeat(81), City.ECUADOR, null))
                .isInstanceOf(InvalidLocationException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"CO", "ec"})
    void onlyEcuadorInTheMvp(String countryCode) {
        assertThatThrownBy(() -> City.create(ID, "Bogotá", countryCode, null))
                .isInstanceOf(InvalidLocationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"170", "17011", "17a1", ""})
    void aCityDpaCodeHasFourDigits(String dpaCode) {
        assertThatThrownBy(() -> City.create(ID, "Quito", City.ECUADOR, dpaCode))
                .isInstanceOf(InvalidLocationException.class);
    }

    @ParameterizedTest
    @ValueSource(strings = {"1701", "1701123", "17011a"})
    void aZoneDpaCodeHasSixDigits(String dpaCode) {
        assertThatThrownBy(() -> Zone.create(ID, CITY, "Iñaquito", ZoneType.URBAN, dpaCode))
                .isInstanceOf(InvalidLocationException.class);
    }

    @Test
    void aZoneNeedsItsCityAndType() {
        assertThatThrownBy(() -> Zone.create(ID, null, "Iñaquito", ZoneType.URBAN, null))
                .isInstanceOf(InvalidLocationException.class);
        assertThatThrownBy(() -> Zone.create(ID, CITY, "Iñaquito", null, null))
                .isInstanceOf(InvalidLocationException.class);
    }

    @Test
    void aChangeKeepsCityTypeAndDpaCode() {
        Zone zone = Zone.create(ID, CITY, "Inaquito", ZoneType.URBAN, "170112");

        assertThat(zone.change("Iñaquito", false))
                .isEqualTo(new Zone(ID, CITY, "Iñaquito", ZoneType.URBAN, "170112", false));
    }

    @Test
    void anAuditEntryKeepsTheStateBeforeAndAfter() {
        City before = City.create(ID, "Quito", City.ECUADOR, "1701");
        UUID admin = UUID.randomUUID();

        LocationChange creation = LocationChange.of(null, before, admin, Instant.EPOCH);
        LocationChange update = LocationChange.of(before, before.change("Quito", false), admin, Instant.EPOCH);

        assertThat(creation.isCreation()).isTrue();
        assertThat(creation.after()).isEqualTo(new LocationChange.State("Quito", true));
        assertThat(update.isCreation()).isFalse();
        assertThat(update.before()).isEqualTo(new LocationChange.State("Quito", true));
        assertThat(update.after()).isEqualTo(new LocationChange.State("Quito", false));
        assertThat(update.kind()).isEqualTo(LocationChange.Kind.CITY);
    }
}
