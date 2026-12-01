import 'package:playtodoo/features/booking/data/in_memory_bookings_api.dart';
import 'package:playtodoo/features/booking/domain/bookable_court.dart';
import 'package:playtodoo/features/booking/domain/player_booking.dart';
import 'package:playtodoo/features/complex_detail/complex_detail_flow.dart';
import 'package:playtodoo/features/complex_detail/data/in_memory_public_complex_api.dart';
import 'package:playtodoo/features/complex_detail/domain/public_complex.dart';
import 'package:playtodoo/features/tenant/data/in_memory_tenant_api.dart';
import 'package:playtodoo/features/tenant/domain/tenant_api.dart';

import '../booking/booking_test_support.dart' show FakeClock;

/// Friday 4 December 2026. The complex is at UTC-5, as in the contract.
const String detailToday = '2026-12-04';
const ComplexTimeZone detailTimeZone = ComplexTimeZone(
  utcOffset: Duration(hours: -5),
);

/// Five 60-minute slots: 18:00 … 22:00.
const CourtHours detailHours = CourtHours(
  opensAt: Duration(hours: 18),
  closesAt: Duration(hours: 23),
);

/// Local [hour] of [day] in the complex, as a UTC instant.
DateTime complexHour(int hour, {String day = detailToday}) =>
    detailTimeZone.toUtc(day, Duration(hours: hour));

/// 12:00 UTC (07:00 in the complex): the same date on any device time zone
/// from UTC-11 to UTC+11, and before every slot.
FakeClock detailClock() => FakeClock(DateTime.utc(2026, 12, 4, 12));

const PublicCourt courtOne = PublicCourt(
  id: 'court-a1',
  name: 'Cancha 1',
  pricePerHourCents: 2500,
  currency: 'USD',
);
const PublicCourt courtTwo = PublicCourt(
  id: 'court-a2',
  name: 'Cancha 2 (sintética)',
  pricePerHourCents: 4000,
  currency: 'USD',
);
const PublicCourt courtOfB = PublicCourt(
  id: 'court-b1',
  name: 'Cancha central',
  pricePerHourCents: 3000,
  currency: 'USD',
);

const PublicComplex complexA = PublicComplex(
  name: 'Canchas El Sol',
  address: 'Av. Amazonas N34-120 y Av. Atahualpa',
  zoneName: 'Iñaquito',
  cityName: 'Quito',
  photos: [
    ComplexPhoto(id: 'photo-1', url: 'https://a.test/photo-1'),
    ComplexPhoto(id: 'photo-2', url: 'https://a.test/photo-2'),
    ComplexPhoto(id: 'photo-3', url: 'https://a.test/photo-3'),
  ],
  courts: [courtOne, courtTwo],
);

const PublicComplex complexB = PublicComplex(
  name: 'Complejo La Esquina',
  address: 'Calle Japón E5-30 y Av. Naciones Unidas',
  zoneName: 'Iñaquito',
  cityName: 'Quito',
  photos: [ComplexPhoto(id: 'photo-b', url: 'https://b.test/photo-b')],
  courts: [courtOfB],
);

/// The mock apis of one complex, kept by the tests to change them and look
/// at what was requested.
class TestComplex {
  TestComplex(
    PublicComplex complex,
    FakeClock clock, {
    Map<String, List<OccupiedRange>> occupiedByOthers = const {},
    Duration latency = Duration.zero,
    TenantAccess access = const ActiveTenant(displayName: 'Complejo'),
  }) : bookings = InMemoryBookingsApi(
         courtDurations: {
           for (final court in complex.courts)
             court.id: const Duration(minutes: 60),
         },
         now: clock.call,
         occupiedByOthers: occupiedByOthers,
         latency: latency,
       ),
       tenant = InMemoryTenantApi(access: access, latency: latency) {
    publicComplex = InMemoryPublicComplexApi(
      complex: complex,
      courtHours: {for (final court in complex.courts) court.id: detailHours},
      utcOffset: detailTimeZone.utcOffset,
      now: clock.call,
      occupancy: (courtId, from, to) =>
          bookings.getCourtOccupancy(courtId: courtId, from: from, to: to),
      latency: latency,
    );
  }

  final InMemoryBookingsApi bookings;
  final InMemoryTenantApi tenant;
  late final InMemoryPublicComplexApi publicComplex;

  ComplexApis get apis => ComplexApis(
    tenant: tenant,
    publicComplex: publicComplex,
    bookings: bookings,
  );

  /// Bookings and blocks of [courtId] on [detailToday].
  Future<List<OccupiedRange>> occupiedToday(String courtId) =>
      bookings.getCourtOccupancy(
        courtId: courtId,
        from: complexHour(0),
        to: complexHour(24),
      );
}
