package com.kuador.platodo.api.locations.infrastructure.persistence.global;

import java.util.Map;
import java.util.function.Supplier;

import org.hibernate.exception.ConstraintViolationException;

import com.kuador.platodo.api.locations.application.DpaCodeTakenException;
import com.kuador.platodo.api.locations.application.LocationNameTakenException;

import jakarta.persistence.EntityManager;

/**
 * Flushes a write of the catalog and turns a violation of its unique indexes (migration V12) into the exception of
 * the contract, so concurrent requests that race for a name or a DPA code get {@code 409} instead of {@code 500}.
 */
final class UniqueLocationIndexes {

    private static final Map<String, Supplier<RuntimeException>> TRANSLATIONS = Map.of(
            "location_city_name_unique", LocationNameTakenException::new,
            "location_zone_name_unique", LocationNameTakenException::new,
            "location_city_dpa_code_unique", DpaCodeTakenException::new,
            "location_zone_dpa_code_unique", DpaCodeTakenException::new);

    private UniqueLocationIndexes() {
    }

    static void flush(EntityManager global) {
        try {
            global.flush();
        } catch (ConstraintViolationException violation) {
            Supplier<RuntimeException> translation = TRANSLATIONS.get(violation.getConstraintName());
            if (translation == null) {
                throw violation;
            }
            throw translation.get();
        }
    }
}
