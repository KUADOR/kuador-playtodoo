import 'dart:io';

import 'package:flutter_test/flutter_test.dart';
import 'package:playtodoo/features/complex_detail/data/http_public_complex_api.dart';
import 'package:playtodoo/features/complex_detail/domain/public_complex.dart';
import 'package:playtodoo/features/complex_detail/domain/public_complex_api.dart';

import '../../../support/fake_api_host.dart';

const String _complex = '/public/complex';
const String _courtId = '6d5c4b3a-2f1e-4d0c-9b8a-7f6e5d4c3b2a';
const String _availability = '/public/courts/$_courtId/availability';

Map<String, Object?> _detail({Object? city, Object? zone, Object? address}) => {
  'name': 'Canchas El Sol',
  'address': address,
  'neighborhood': null,
  'city': city,
  'zone': zone,
  'latitude': -0.1765,
  'longitude': -78.4802,
  'timeZone': 'America/Guayaquil',
  'photos': [
    {'id': 'p1', 'url': 'http://example.test/p1', 'cover': true},
    {'id': 'p2', 'url': 'http://example.test/p2', 'cover': false},
  ],
  'courts': [
    {
      'id': _courtId,
      'name': 'Cancha 1',
      'pricePerHourCents': 2500,
      'currency': 'USD',
    },
    {
      'id': 'c2',
      'name': 'Cancha 2',
      'pricePerHourCents': null,
      'currency': 'USD',
    },
  ],
};

void main() {
  late FakeApiHost host;
  late HttpPublicComplexApi api;

  setUp(() async {
    host = await FakeApiHost.start();
    api = HttpPublicComplexApi(apiBaseUrl: host.apiBaseUrl);
  });

  tearDown(() => host.close());

  group('getComplex', () {
    test('reads the detail on the host of the complex, without '
        'credentials', () async {
      host.answer(
        _complex,
        _detail(
          address: 'Av. Amazonas N34-120',
          city: {'id': 'c', 'name': 'Quito'},
          zone: {'id': 'z', 'name': 'Iñaquito'},
        ),
      );

      final complex = await api.getComplex();

      final request = host.requests.single;
      expect(request.uri.path, '/api/v1/public/complex');
      expect(request.headers.value(HttpHeaders.authorizationHeader), isNull);
      expect(complex.name, 'Canchas El Sol');
      expect(complex.address, 'Av. Amazonas N34-120');
      expect(complex.cityName, 'Quito');
      expect(complex.zoneName, 'Iñaquito');
      expect(complex.photos.map((photo) => photo.id), ['p1', 'p2']);
      expect(complex.courts.first.pricePerHourCents, 2500);
      expect(complex.courts.last.pricePerHourCents, isNull);
    });

    test('keeps the location empty while the profile is incomplete', () async {
      host.answer(_complex, _detail());

      final complex = await api.getComplex();

      expect(complex.address, isNull);
      expect(complex.cityName, isNull);
      expect(complex.zoneName, isNull);
    });

    final problems = <String, PublicComplexProblemCode>{
      'TENANT_UNAVAILABLE': PublicComplexProblemCode.tenantUnavailable,
      'TENANT_NOT_FOUND': PublicComplexProblemCode.tenantNotFound,
      'INTERNAL_ERROR': PublicComplexProblemCode.unexpected,
    };
    problems.forEach((code, expected) {
      test('maps the problem $code', () async {
        host.answerProblem(_complex, HttpStatus.forbidden, code);

        await expectLater(
          api.getComplex(),
          throwsA(
            isA<PublicComplexProblem>().having((p) => p.code, 'code', expected),
          ),
        );
      });
    });

    test('reports a detail without courts as outside the contract', () async {
      host.answer(_complex, {..._detail()}..remove('courts'));

      await expectLater(
        api.getComplex(),
        throwsA(
          isA<PublicComplexProblem>().having(
            (p) => p.code,
            'code',
            PublicComplexProblemCode.unexpected,
          ),
        ),
      );
    });

    test('reports a refused connection as a connection failure', () async {
      await host.close();

      await expectLater(
        api.getComplex(),
        throwsA(isA<PublicComplexConnectionFailure>()),
      );
    });
  });

  group('getCourtAvailability', () {
    test('asks for the date and keeps the offset of the complex', () async {
      host.answer(_availability, {
        'courtId': _courtId,
        'date': '2026-12-04',
        'timeZone': 'America/Guayaquil',
        'slotMinutes': 60,
        'slots': [
          {
            'start': '2026-12-04T18:00:00-05:00',
            'end': '2026-12-04T19:00:00-05:00',
            'status': 'FREE',
          },
          {
            'start': '2026-12-04T19:00:00-05:00',
            'end': '2026-12-04T20:00:00-05:00',
            'status': 'OCCUPIED',
          },
        ],
      });

      final availability = await api.getCourtAvailability(
        courtId: _courtId,
        date: '2026-12-04',
      );

      expect(host.requests.single.uri.queryParameters, {'date': '2026-12-04'});
      expect(availability.slotMinutes, 60);
      final [free, occupied] = availability.slots;
      expect(free.start, DateTime.utc(2026, 12, 4, 23));
      expect(free.utcOffset, const Duration(hours: -5));
      expect(free.status, PublicSlotStatus.free);
      expect(occupied.status, PublicSlotStatus.occupied);
    });

    test('reads a UTC instant with a zero offset', () async {
      host.answer(_availability, {
        'courtId': _courtId,
        'date': '2026-12-04',
        'slotMinutes': 60,
        'slots': [
          {
            'start': '2026-12-04T18:00:00Z',
            'end': '2026-12-04T19:00:00Z',
            'status': 'FREE',
          },
        ],
      });

      final availability = await api.getCourtAvailability(
        courtId: _courtId,
        date: '2026-12-04',
      );

      expect(availability.slots.single.utcOffset, Duration.zero);
    });

    test('maps 404 COURT_NOT_FOUND', () async {
      host.answerProblem(_availability, HttpStatus.notFound, 'COURT_NOT_FOUND');

      await expectLater(
        api.getCourtAvailability(courtId: _courtId, date: '2026-12-04'),
        throwsA(
          isA<PublicComplexProblem>().having(
            (p) => p.code,
            'code',
            PublicComplexProblemCode.courtNotFound,
          ),
        ),
      );
    });

    test('reports an unknown slot status as outside the contract', () async {
      host.answer(_availability, {
        'courtId': _courtId,
        'date': '2026-12-04',
        'slotMinutes': 60,
        'slots': [
          {'start': '2026-12-04T18:00:00-05:00', 'status': 'HELD'},
        ],
      });

      await expectLater(
        api.getCourtAvailability(courtId: _courtId, date: '2026-12-04'),
        throwsA(isA<PublicComplexProblem>()),
      );
    });
  });
}
