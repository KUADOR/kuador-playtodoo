package com.kuador.platodo.api.complexes.domain;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The slots of a court on one local date: consecutive slots of {@code slotDuration} from the opening of each stretch
 * of its operating hours, as long as a whole slot fits before the stretch closes.
 */
public final class DailySlots {

    private final List<TimeRange> slots;

    public DailySlots(LocalDate date, ZoneId timeZone, Duration slotDuration, List<OpeningHours> openingHours) {
        Objects.requireNonNull(date, "date");
        Objects.requireNonNull(timeZone, "timeZone");
        Objects.requireNonNull(slotDuration, "slotDuration");
        if (slotDuration.isNegative() || slotDuration.isZero()) {
            throw new IllegalArgumentException("A slot must last more than zero: " + slotDuration);
        }
        this.slots = openingHours.stream()
                .flatMap(stretch -> slotsWithin(date, timeZone, slotDuration, stretch).stream())
                .sorted(Comparator.comparing(TimeRange::start))
                .toList();
    }

    /** From the start of the first slot to the end of the last one; empty when the court does not operate. */
    public Optional<TimeRange> span() {
        if (slots.isEmpty()) {
            return Optional.empty();
        }
        Instant lastEnd = slots.stream().map(TimeRange::end).max(Comparator.naturalOrder()).orElseThrow();
        return Optional.of(new TimeRange(slots.getFirst().start(), lastEnd));
    }

    /**
     * The slots that have not started at {@code now}, ordered by start; a slot that overlaps any of the
     * {@code occupied} ranges is {@link SlotStatus#OCCUPIED}.
     */
    public List<Slot> offeredAfter(Instant now, List<TimeRange> occupied) {
        return slots.stream()
                .filter(slot -> slot.start().isAfter(now))
                .map(slot -> new Slot(slot, statusOf(slot, occupied)))
                .toList();
    }

    private static SlotStatus statusOf(TimeRange slot, List<TimeRange> occupied) {
        return occupied.stream().anyMatch(slot::overlaps) ? SlotStatus.OCCUPIED : SlotStatus.FREE;
    }

    private static List<TimeRange> slotsWithin(LocalDate date, ZoneId timeZone, Duration slotDuration,
            OpeningHours stretch) {
        Instant opens = date.atTime(stretch.opens()).atZone(timeZone).toInstant();
        Instant closes = stretch.closesAtEndOfDay()
                ? date.plusDays(1).atStartOfDay(timeZone).toInstant()
                : date.atTime(stretch.closes()).atZone(timeZone).toInstant();
        List<TimeRange> within = new ArrayList<>();
        for (Instant start = opens; !start.plus(slotDuration).isAfter(closes); start = start.plus(slotDuration)) {
            within.add(new TimeRange(start, start.plus(slotDuration)));
        }
        return within;
    }
}
