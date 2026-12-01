package com.kuador.platodo.api.complexes.application.port.out;

import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

import com.kuador.platodo.api.complexes.domain.OpeningHours;

/**
 * Courts of the active tenant with their price and schedule, owned by the module that registers courts (the prior
 * courts epic, consumed here by contract). The public detail and the availability only read it.
 */
public interface PublicCourts {

    /** The active courts of the complex, in any order. */
    List<PublicCourt> activeCourts();

    /**
     * How the court operates on {@code date} (local date of the complex): its slot duration and its operating hours,
     * empty hours when it is closed that day. Empty when there is no active court with this id in the tenant.
     */
    Optional<CourtDay> dayOf(UUID courtId, LocalDate date);

    /** @param pricePerHourCents cents of USD per hour; null while the court has no price */
    record PublicCourt(UUID id, String name, Long pricePerHourCents) {

        public PublicCourt {
            Objects.requireNonNull(id, "id");
            Objects.requireNonNull(name, "name");
        }
    }

    record CourtDay(Duration slotDuration, List<OpeningHours> openingHours) {

        public CourtDay {
            Objects.requireNonNull(slotDuration, "slotDuration");
            openingHours = List.copyOf(openingHours);
        }
    }
}
