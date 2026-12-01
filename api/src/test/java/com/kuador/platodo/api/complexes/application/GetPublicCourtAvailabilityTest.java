package com.kuador.platodo.api.complexes.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.kuador.platodo.api.complexes.domain.ComplexDefaults;
import com.kuador.platodo.api.complexes.domain.OpeningHours;
import com.kuador.platodo.api.complexes.domain.Slot;
import com.kuador.platodo.api.complexes.domain.SlotStatus;
import com.kuador.platodo.api.complexes.domain.TimeRange;
import com.kuador.platodo.api.complexes.support.StubCourtOccupancy;
import com.kuador.platodo.api.complexes.support.StubPublicCourts;
import com.kuador.platodo.api.complexes.support.StubResolvedComplex;

/** Public availability of a court (criteria 12, 14 and 15 of PLATODO-97). */
class GetPublicCourtAvailabilityTest {

    private static final LocalDate FRIDAY = LocalDate.parse("2026-12-04");
    private static final Instant THURSDAY_NOON = Instant.parse("2026-12-03T17:00:00Z");
    private static final Duration ONE_HOUR = Duration.ofHours(1);

    private final StubResolvedComplex complex = new StubResolvedComplex();
    private final StubPublicCourts courts = new StubPublicCourts();
    private final StubCourtOccupancy occupancy = new StubCourtOccupancy();

    private UUID court;

    @BeforeEach
    void addCourt() {
        court = courts.addCourt("Cancha 1", 2500L, ONE_HOUR, new OpeningHours(LocalTime.of(18, 0), LocalTime.of(21, 0)));
    }

    @Test
    void offersSlotsOfSixtyMinutesInTheTimeZoneOfTheComplex_criterion12() {
        CourtAvailability availability = availabilityAt(THURSDAY_NOON).on(court, FRIDAY);

        assertThat(availability.courtId()).isEqualTo(court);
        assertThat(availability.date()).isEqualTo(FRIDAY);
        assertThat(availability.timeZone()).isEqualTo(ComplexDefaults.TIME_ZONE);
        assertThat(availability.slotDuration()).isEqualTo(ONE_HOUR);
        assertThat(availability.slots()).extracting(Slot::range)
                .containsExactly(range("18:00", "19:00"), range("19:00", "20:00"), range("20:00", "21:00"));
        assertThat(availability.slots()).extracting(Slot::status).containsOnly(SlotStatus.FREE);
    }

    @Test
    void aSlotTakenByABookingOrABlockIsOccupied_criterion14() {
        occupancy.occupy(court, range("19:00", "20:00"));

        assertThat(availabilityAt(THURSDAY_NOON).on(court, FRIDAY).slots()).extracting(Slot::status)
                .containsExactly(SlotStatus.FREE, SlotStatus.OCCUPIED, SlotStatus.FREE);
    }

    @Test
    void readsTheOccupancyOfTheWholeDayOnceAndLive_criterion15() {
        GetPublicCourtAvailability availability = availabilityAt(THURSDAY_NOON);
        availability.on(court, FRIDAY);
        occupancy.occupy(court, range("18:00", "19:00"));

        assertThat(availability.on(court, FRIDAY).slots().getFirst().status()).isEqualTo(SlotStatus.OCCUPIED);
        assertThat(occupancy.askedRanges()).containsExactly(range("18:00", "21:00"), range("18:00", "21:00"));
    }

    @Test
    void slotsThatAlreadyStartedAreNotOffered() {
        Instant fridayAtSevenThirty = OffsetDateTime.parse("2026-12-04T19:30:00-05:00").toInstant();

        assertThat(availabilityAt(fridayAtSevenThirty).on(court, FRIDAY).slots()).extracting(Slot::range)
                .containsExactly(range("20:00", "21:00"));
    }

    @Test
    void aPastDateHasNoSlotsAndDoesNotReadTheOccupancy() {
        Instant saturday = Instant.parse("2026-12-05T17:00:00Z");

        assertThat(availabilityAt(saturday).on(court, FRIDAY).slots()).isEmpty();
        assertThat(occupancy.askedRanges()).isEmpty();
    }

    @Test
    void aClosedDayHasNoSlotsAndDoesNotReadTheOccupancy() {
        UUID closedCourt = courts.addCourt("Cancha cerrada", 2500L, ONE_HOUR);

        assertThat(availabilityAt(THURSDAY_NOON).on(closedCourt, FRIDAY).slots()).isEmpty();
        assertThat(occupancy.askedRanges()).isEmpty();
    }

    @Test
    void aCourtThatIsNotAnActiveCourtOfTheComplexIsNotFound() {
        UUID unknown = UUID.randomUUID();

        assertThatThrownBy(() -> availabilityAt(THURSDAY_NOON).on(unknown, FRIDAY))
                .isInstanceOf(CourtNotFoundException.class);
    }

    @Test
    void aComplexThatIsNotActiveAnswersAsUnavailable() {
        complex.deactivate();

        assertThatThrownBy(() -> availabilityAt(THURSDAY_NOON).on(court, FRIDAY))
                .isInstanceOf(ComplexUnavailableException.class);
        assertThat(occupancy.askedRanges()).isEmpty();
    }

    private GetPublicCourtAvailability availabilityAt(Instant now) {
        return new GetPublicCourtAvailability(complex, courts, occupancy, Clock.fixed(now, ZoneOffset.UTC));
    }

    private static TimeRange range(String start, String end) {
        return new TimeRange(fridayAt(start), fridayAt(end));
    }

    private static Instant fridayAt(String localTime) {
        return OffsetDateTime.parse("2026-12-04T" + localTime + ":00-05:00").toInstant();
    }
}
