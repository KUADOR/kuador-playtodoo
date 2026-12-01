package com.kuador.platodo.api.locations.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.kuador.platodo.api.locations.application.port.in.LocationLookup.CityAndZone;
import com.kuador.platodo.api.locations.application.port.out.Cities;
import com.kuador.platodo.api.locations.application.port.out.Zones;
import com.kuador.platodo.api.locations.domain.City;
import com.kuador.platodo.api.locations.domain.Zone;
import com.kuador.platodo.api.locations.domain.ZoneType;

/** The location port other modules use to check a city and zone (the {@code UbicacionesCatalogo} of ADR-008). */
class LookUpLocationsTest {

    private final City quito = City.create(UUID.randomUUID(), "Quito", City.ECUADOR, "1701");
    private final City cuenca = new City(UUID.randomUUID(), "Cuenca", City.ECUADOR, "0101", false);
    private final Zone inaquito = Zone.create(UUID.randomUUID(), quito.id(), "Iñaquito", ZoneType.URBAN, "170112");
    private final Zone yanuncay = Zone.create(UUID.randomUUID(), cuenca.id(), "Yanuncay", ZoneType.URBAN, "010111");

    private final LookUpLocations lookup = new LookUpLocations(
            new MapCities(Map.of(quito.id(), quito, cuenca.id(), cuenca)),
            new MapZones(Map.of(inaquito.id(), inaquito, yanuncay.id(), yanuncay)));

    @Test
    void namesACityAndOneOfItsZones() {
        assertThat(lookup.find(quito.id(), inaquito.id())).contains(
                new CityAndZone(quito.id(), "Quito", true, inaquito.id(), "Iñaquito", true));
        assertThat(lookup.find(quito.id(), inaquito.id())).get().extracting(CityAndZone::selectable).isEqualTo(true);
    }

    @Test
    void aZoneOfAnotherCityOrAnUnknownOneIsNotFound() {
        assertThat(lookup.find(quito.id(), yanuncay.id())).isEmpty();
        assertThat(lookup.find(quito.id(), UUID.randomUUID())).isEmpty();
        assertThat(lookup.find(UUID.randomUUID(), inaquito.id())).isEmpty();
    }

    @Test
    void anInactiveCityIsFoundButNotSelectable() {
        assertThat(lookup.find(cuenca.id(), yanuncay.id())).get()
                .extracting(CityAndZone::selectable).isEqualTo(false);
    }

    private record MapCities(Map<UUID, City> byId) implements Cities {

        @Override
        public List<City> list(Optional<Boolean> active) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<City> find(UUID id) {
            return Optional.ofNullable(byId.get(id));
        }

        @Override
        public Optional<City> lock(UUID id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void insert(City city) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void update(City city) {
            throw new UnsupportedOperationException();
        }
    }

    private record MapZones(Map<UUID, Zone> byId) implements Zones {

        @Override
        public List<Zone> ofCity(UUID cityId, Optional<Boolean> active) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<Zone> find(UUID id) {
            return Optional.ofNullable(byId.get(id));
        }

        @Override
        public Optional<Zone> lock(UUID id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void insert(Zone zone) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void update(Zone zone) {
            throw new UnsupportedOperationException();
        }
    }
}
