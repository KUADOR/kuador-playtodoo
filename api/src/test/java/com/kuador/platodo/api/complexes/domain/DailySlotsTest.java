package com.kuador.platodo.api.complexes.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.List;

import org.junit.jupiter.api.Test;

/** Slots of 60 minutes in America/Guayaquil (UTC-5), as the public availability offers them (criterion 12). */
class DailySlotsTest {

    private static final LocalDate FRIDAY = LocalDate.parse("2026-12-04");
    private static final Duration ONE_HOUR = Duration.ofHours(1);
    private static final Instant DAY_BEFORE = Instant.parse("2026-12-03T12:00:00Z");

    @Test
    void offersConsecutiveSlotsOfTheDurationWithinTheOperatingHoursInTheTimeZoneOfTheComplex() {
        DailySlots slots = fridayFrom(new OpeningHours(LocalTime.of(18, 0), LocalTime.of(21, 0)));

        assertThat(slots.offeredAfter(DAY_BEFORE, List.of()))
                .extracting(Slot::range)
                .containsExactly(range("18:00", "19:00"), range("19:00", "20:00"), range("20:00", "21:00"));
    }

    @Test
    void aSlotThatDoesNotFitBeforeClosingIsNotOffered() {
        DailySlots slots = fridayFrom(new OpeningHours(LocalTime.of(18, 0), LocalTime.of(20, 30)));

        assertThat(slots.offeredAfter(DAY_BEFORE, List.of()))
                .extracting(Slot::range)
                .containsExactly(range("18:00", "19:00"), range("19:00", "20:00"));
    }

    @Test
    void midnightAsClosingMeansTheEndOfTheDay() {
        DailySlots slots = fridayFrom(new OpeningHours(LocalTime.of(22, 0), LocalTime.MIDNIGHT));

        assertThat(slots.offeredAfter(DAY_BEFORE, List.of()))
                .extracting(Slot::range)
                .containsExactly(range("22:00", "23:00"),
                        new TimeRange(at("23:00"), OffsetDateTime.parse("2026-12-05T00:00:00-05:00").toInstant()));
    }

    @Test
    void slotsOfSeveralStretchesAreOrderedByStart() {
        DailySlots slots = fridayFrom(
                new OpeningHours(LocalTime.of(19, 0), LocalTime.of(20, 0)),
                new OpeningHours(LocalTime.of(8, 0), LocalTime.of(9, 0)));

        assertThat(slots.offeredAfter(DAY_BEFORE, List.of()))
                .extracting(Slot::range)
                .containsExactly(range("08:00", "09:00"), range("19:00", "20:00"));
    }

    @Test
    void slotsThatAlreadyStartedAreNotOffered() {
        DailySlots slots = fridayFrom(new OpeningHours(LocalTime.of(18, 0), LocalTime.of(21, 0)));

        assertThat(slots.offeredAfter(at("19:00"), List.of()))
                .extracting(Slot::range)
                .containsExactly(range("20:00", "21:00"));
        assertThat(slots.offeredAfter(at("18:30"), List.of()))
                .extracting(Slot::range)
                .containsExactly(range("19:00", "20:00"), range("20:00", "21:00"));
    }

    @Test
    void aSlotOverlappedByAnOccupiedPeriodIsOccupiedAndTheOthersAreFree_criterion14() {
        DailySlots slots = fridayFrom(new OpeningHours(LocalTime.of(18, 0), LocalTime.of(22, 0)));
        List<TimeRange> occupied = List.of(range("19:00", "20:30"));

        assertThat(slots.offeredAfter(DAY_BEFORE, occupied))
                .extracting(Slot::status)
                .containsExactly(SlotStatus.FREE, SlotStatus.OCCUPIED, SlotStatus.OCCUPIED, SlotStatus.FREE);
    }

    @Test
    void anOccupiedPeriodThatOnlyTouchesASlotDoesNotOccupyIt() {
        DailySlots slots = fridayFrom(new OpeningHours(LocalTime.of(18, 0), LocalTime.of(20, 0)));

        assertThat(slots.offeredAfter(DAY_BEFORE, List.of(range("17:00", "18:00"), range("20:00", "21:00"))))
                .extracting(Slot::status)
                .containsOnly(SlotStatus.FREE);
    }

    @Test
    void theSpanGoesFromTheFirstSlotToTheEndOfTheLastOne() {
        DailySlots slots = fridayFrom(
                new OpeningHours(LocalTime.of(8, 0), LocalTime.of(10, 0)),
                new OpeningHours(LocalTime.of(18, 0), LocalTime.of(21, 30)));

        assertThat(slots.span()).contains(range("08:00", "21:00"));
    }

    @Test
    void aClosedDayHasNoSlotsAndNoSpan() {
        DailySlots slots = fridayFrom();

        assertThat(slots.span()).isEmpty();
        assertThat(slots.offeredAfter(DAY_BEFORE, List.of())).isEmpty();
    }

    @Test
    void rejectsASlotWithoutDuration() {
        assertThatThrownBy(() -> new DailySlots(FRIDAY, ComplexDefaults.TIME_ZONE, Duration.ZERO, List.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void rejectsOpeningHoursThatCloseBeforeTheyOpen() {
        assertThatThrownBy(() -> new OpeningHours(LocalTime.of(20, 0), LocalTime.of(18, 0)))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static DailySlots fridayFrom(OpeningHours... openingHours) {
        return new DailySlots(FRIDAY, ComplexDefaults.TIME_ZONE, ONE_HOUR, List.of(openingHours));
    }

    private static TimeRange range(String start, String end) {
        return new TimeRange(at(start), at(end));
    }

    /** An instant of Friday 2026-12-04 in Guayaquil. */
    private static Instant at(String localTime) {
        return OffsetDateTime.parse("2026-12-04T" + localTime + ":00-05:00").toInstant();
    }
}
