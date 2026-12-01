import 'package:flutter_test/flutter_test.dart';
import 'package:playtodoo/features/booking/domain/player_booking.dart';
import 'package:playtodoo/features/booking/presentation/court_schedule.dart';
import 'package:playtodoo/features/complex_detail/presentation/public_court_schedule.dart';
import 'package:playtodoo/shared/ui/booking_calendar/calendar_types.dart';

import '../../booking/booking_test_support.dart' show FakeClock;
import '../complex_detail_test_support.dart';

void main() {
  late FakeClock clock;

  setUp(() => clock = detailClock());

  test('turns the public availability into calendar days in the local time '
      'of the complex', () async {
    final complex = TestComplex(
      complexA,
      clock,
      occupiedByOthers: {
        courtOne.id: [
          OccupiedRange(start: complexHour(18), end: complexHour(19)),
        ],
      },
    );
    final schedule = PublicCourtSchedule(
      api: complex.publicComplex,
      courtId: courtOne.id,
    );

    final loaded = await schedule.loadDays(
      const DateRange(from: detailToday, to: detailToday),
    );

    expect(loaded.slotMinutes, 60);
    expect(loaded.timeZone?.utcOffset, detailTimeZone.utcOffset);
    final [day] = loaded.days;
    expect(day.date, detailToday);
    expect(day.slots.map((slot) => slot.start), [
      '18:00',
      '19:00',
      '20:00',
      '21:00',
      '22:00',
    ]);
    expect(day.slots.first.availability, SlotAvailability.occupied);
    expect(day.slots[1].availability, SlotAvailability.available);
  });

  test('a week asks one date per day, only for its own court', () async {
    final complex = TestComplex(complexA, clock);
    final schedule = PublicCourtSchedule(
      api: complex.publicComplex,
      courtId: courtTwo.id,
    );

    final loaded = await schedule.loadDays(
      const DateRange(from: '2026-11-30', to: '2026-12-06'),
    );

    expect(loaded.days.map((day) => day.date), [
      '2026-11-30',
      '2026-12-01',
      '2026-12-02',
      '2026-12-03',
      '2026-12-04',
      '2026-12-05',
      '2026-12-06',
    ]);
    expect(complex.publicComplex.requestedCourtIds, everyElement(courtTwo.id));
    // Days before today have no slot left.
    expect(loaded.days.first.slots, isEmpty);
  });

  test('a range without slots has no time zone to book with', () async {
    final complex = TestComplex(complexA, clock);
    final schedule = PublicCourtSchedule(
      api: complex.publicComplex,
      courtId: courtOne.id,
    );

    final loaded = await schedule.loadDays(
      const DateRange(from: '2026-12-01', to: '2026-12-01'),
    );

    expect(loaded.timeZone, isNull);
  });

  test('connection failures and api problems become a schedule failure', () {
    final complex = TestComplex(complexA, clock);
    final schedule = PublicCourtSchedule(
      api: complex.publicComplex,
      courtId: courtOfB.id,
    );
    const today = DateRange(from: detailToday, to: detailToday);

    expect(
      schedule.loadDays(today),
      throwsA(isA<CourtScheduleFailure>()),
      reason: 'a court of another complex is not found',
    );

    complex.publicComplex.isOffline = true;
    expect(
      PublicCourtSchedule(
        api: complex.publicComplex,
        courtId: courtOne.id,
      ).loadDays(today),
      throwsA(isA<CourtScheduleFailure>()),
    );
  });
}
