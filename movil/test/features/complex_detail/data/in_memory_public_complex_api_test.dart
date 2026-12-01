import 'package:flutter_test/flutter_test.dart';
import 'package:playtodoo/features/booking/domain/player_booking.dart';
import 'package:playtodoo/features/complex_detail/domain/public_complex.dart';
import 'package:playtodoo/features/complex_detail/domain/public_complex_api.dart';

import '../../booking/booking_test_support.dart' show FakeClock;
import '../complex_detail_test_support.dart';

void main() {
  late FakeClock clock;

  setUp(() => clock = detailClock());

  test('answers the 60-minute slots of the day; a booked range is '
      'OCCUPIED', () async {
    final complex = TestComplex(
      complexA,
      clock,
      occupiedByOthers: {
        courtOne.id: [
          OccupiedRange(start: complexHour(19), end: complexHour(20)),
        ],
      },
    );

    final availability = await complex.publicComplex.getCourtAvailability(
      courtId: courtOne.id,
      date: detailToday,
    );

    expect(availability.slotMinutes, 60);
    expect(availability.slots.map((slot) => slot.start), [
      for (final hour in [18, 19, 20, 21, 22]) complexHour(hour),
    ]);
    expect(availability.slots.map((slot) => slot.status), [
      PublicSlotStatus.free,
      PublicSlotStatus.occupied,
      PublicSlotStatus.free,
      PublicSlotStatus.free,
      PublicSlotStatus.free,
    ]);
    expect(availability.slots.first.utcOffset, detailTimeZone.utcOffset);
  });

  test('slots that already started are not returned', () async {
    clock.current = complexHour(20);
    final complex = TestComplex(complexA, clock);

    final availability = await complex.publicComplex.getCourtAvailability(
      courtId: courtOne.id,
      date: detailToday,
    );

    expect(availability.slots.map((slot) => slot.start), [
      complexHour(21),
      complexHour(22),
    ]);
  });

  test('a court of another complex answers COURT_NOT_FOUND', () async {
    final complex = TestComplex(complexA, clock);

    await expectLater(
      complex.publicComplex.getCourtAvailability(
        courtId: courtOfB.id,
        date: detailToday,
      ),
      throwsA(
        isA<PublicComplexProblem>().having(
          (problem) => problem.code,
          'code',
          PublicComplexProblemCode.courtNotFound,
        ),
      ),
    );
  });

  test('offline and problem switches make the calls fail', () async {
    final complex = TestComplex(complexA, clock);

    complex.publicComplex.isOffline = true;
    await expectLater(
      complex.publicComplex.getComplex(),
      throwsA(isA<PublicComplexConnectionFailure>()),
    );

    complex.publicComplex
      ..isOffline = false
      ..problem = PublicComplexProblemCode.tenantUnavailable;
    await expectLater(
      complex.publicComplex.getComplex(),
      throwsA(isA<PublicComplexProblem>()),
    );
  });
}
