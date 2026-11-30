package com.kuador.platodo.api.complexes.application;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import javax.sql.DataSource;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import com.kuador.platodo.api.bookings.application.CancelOwnPendingBooking;
import com.kuador.platodo.api.bookings.application.CreatePendingBooking;
import com.kuador.platodo.api.bookings.application.ReadCourtOccupancy;
import com.kuador.platodo.api.bookings.domain.Booking;
import com.kuador.platodo.api.bookings.domain.BookingOverlapException;
import com.kuador.platodo.api.bookings.infrastructure.persistence.PostgresBookingRepository;
import com.kuador.platodo.api.bookings.support.MutableClock;
import com.kuador.platodo.api.bookings.support.RecordingBookingEvents;
import com.kuador.platodo.api.bookings.support.StubCourtSlotRules;
import com.kuador.platodo.api.bookings.support.StubCurrentPlayer;
import com.kuador.platodo.api.complexes.domain.OpeningHours;
import com.kuador.platodo.api.complexes.domain.Slot;
import com.kuador.platodo.api.complexes.domain.SlotStatus;
import com.kuador.platodo.api.complexes.infrastructure.bookings.BookingsCourtOccupancy;
import com.kuador.platodo.api.complexes.support.StubPublicCourts;
import com.kuador.platodo.api.complexes.support.StubResolvedComplex;
import com.kuador.platodo.api.support.TenantDatabase;

/**
 * The public availability read while players book the same slot at the same time, on PostgreSQL with the real booking
 * flow of ADR-006 and the occupancy that Bookings offers to other modules (criteria 14 and 15 of PLATODO-97).
 */
class PublicAvailabilityConcurrencyIT {

    /** Thursday 13:00 in Guayaquil. */
    private static final Instant NOW = Instant.parse("2026-12-03T18:00:00Z");
    private static final LocalDate FRIDAY = LocalDate.parse("2026-12-04");
    /** Friday 20:00 in Guayaquil. */
    private static final Instant FRIDAY_EIGHT_PM = Instant.parse("2026-12-05T01:00:00Z");
    private static final Duration ONE_HOUR = Duration.ofHours(1);
    private static final int CONCURRENT_BOOKINGS = 8;
    private static final int CONCURRENT_READS = 8;

    private static DataSource tenant;

    private final MutableClock clock = new MutableClock(NOW);
    private final StubCourtSlotRules slotRules = new StubCourtSlotRules();
    private final StubPublicCourts publicCourts = new StubPublicCourts();
    private final StubCurrentPlayer currentPlayer = new StubCurrentPlayer();

    private CreatePendingBooking createBooking;
    private CancelOwnPendingBooking cancelBooking;
    private GetPublicCourtAvailability availability;
    private UUID court;

    @BeforeAll
    static void migrateTenant() {
        tenant = TenantDatabase.migratedTenant("tenant_public_availability");
    }

    @BeforeEach
    void composeUseCases() {
        PostgresBookingRepository bookings = new PostgresBookingRepository(JdbcClient.create(tenant));
        TransactionTemplate transactions = new TransactionTemplate(new DataSourceTransactionManager(tenant));
        RecordingBookingEvents events = new RecordingBookingEvents();
        createBooking = new CreatePendingBooking(bookings, slotRules, currentPlayer, events, transactions, clock);
        cancelBooking = new CancelOwnPendingBooking(bookings, currentPlayer, events, transactions, clock);
        availability = new GetPublicCourtAvailability(new StubResolvedComplex(), publicCourts,
                new BookingsCourtOccupancy(new ReadCourtOccupancy(bookings, clock)), clock);
        court = slotRules.addCourt(ONE_HOUR);
        publicCourts.addCourt(court, "Cancha 1", 2500L, ONE_HOUR,
                new OpeningHours(LocalTime.of(18, 0), LocalTime.of(22, 0)));
    }

    @Test
    void whilePlayersBookTheSameSlotAtOnceOneWinsAndTheSlotEndsOccupiedNeverFree() throws Exception {
        List<Callable<SlotStatus>> requests = new ArrayList<>();
        for (int request = 0; request < CONCURRENT_BOOKINGS; request++) {
            UUID player = UUID.randomUUID();
            requests.add(() -> book(player) ? SlotStatus.OCCUPIED : null);
        }
        for (int read = 0; read < CONCURRENT_READS; read++) {
            requests.add(this::statusOfEightPm);
        }

        List<SlotStatus> outcomes = runAtTheSameTime(requests);

        List<SlotStatus> bookingOutcomes = outcomes.subList(0, CONCURRENT_BOOKINGS);
        assertThat(bookingOutcomes).containsOnlyOnce(SlotStatus.OCCUPIED);
        assertThat(outcomes.subList(CONCURRENT_BOOKINGS, outcomes.size()))
                .as("every concurrent read answers a status, before or after the winning commit")
                .doesNotContainNull();
        assertThat(statusOfEightPm()).isEqualTo(SlotStatus.OCCUPIED);
        assertThat(slotsOfFriday()).extracting(Slot::status)
                .containsExactly(SlotStatus.FREE, SlotStatus.FREE, SlotStatus.OCCUPIED, SlotStatus.FREE);
    }

    @Test
    void aCancelledBookingFreesTheSlotOnTheNextRead_criterion15() {
        UUID player = UUID.randomUUID();
        currentPlayer.actAs(player);
        Booking booking = createBooking.create(new CreatePendingBooking.Command(court, FRIDAY_EIGHT_PM, false));
        assertThat(statusOfEightPm()).isEqualTo(SlotStatus.OCCUPIED);

        cancelBooking.cancel(booking.id());

        assertThat(statusOfEightPm()).isEqualTo(SlotStatus.FREE);
    }

    @Test
    void aPendingBookingPastItsHoldNoLongerOccupiesTheSlot() {
        currentPlayer.actAs(UUID.randomUUID());
        createBooking.create(new CreatePendingBooking.Command(court, FRIDAY_EIGHT_PM, false));

        clock.advance(Booking.PENDING_HOLD);

        assertThat(statusOfEightPm()).isEqualTo(SlotStatus.FREE);
    }

    private boolean book(UUID player) {
        currentPlayer.actAs(player);
        try {
            createBooking.create(new CreatePendingBooking.Command(court, FRIDAY_EIGHT_PM, false));
            return true;
        } catch (BookingOverlapException rejected) {
            return false;
        }
    }

    private SlotStatus statusOfEightPm() {
        return slotsOfFriday().stream()
                .filter(slot -> slot.range().start().equals(FRIDAY_EIGHT_PM))
                .findFirst()
                .orElseThrow()
                .status();
    }

    private List<Slot> slotsOfFriday() {
        return availability.on(court, FRIDAY).slots();
    }

    private static <T> List<T> runAtTheSameTime(List<Callable<T>> tasks) throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<T> outcomes = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(tasks.size())) {
            List<Future<T>> futures = tasks.stream()
                    .map(task -> executor.submit(() -> {
                        start.await();
                        return task.call();
                    }))
                    .toList();
            start.countDown();
            for (Future<T> future : futures) {
                outcomes.add(future.get());
            }
        }
        return outcomes;
    }
}
