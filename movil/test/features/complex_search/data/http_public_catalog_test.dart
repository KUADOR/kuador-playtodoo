import 'dart:io';

import 'package:flutter_test/flutter_test.dart';
import 'package:playtodoo/features/complex_search/data/http_public_catalog.dart';
import 'package:playtodoo/features/complex_search/domain/complex_search_api.dart';
import 'package:playtodoo/features/complex_search/domain/complex_summary.dart';
import 'package:playtodoo/features/complex_search/domain/zone_suggestions_api.dart';

import '../../../support/fake_api_host.dart';

const String _nearby = '/public/complexes/nearby';
const String _byZone = '/public/complexes/by-zone';
const String _suggestions = '/public/locations/zones/suggestions';

Map<String, Object?> _card({
  String subdomain = 'canchas-el-sol',
  Object? minCents = 2500,
  Object? maxCents = 4000,
  num? distanceKm,
}) => {
  'subdomain': subdomain,
  'name': 'Canchas El Sol',
  'address': 'Av. Amazonas N34-120 y Av. Atahualpa',
  'cityName': 'Quito',
  'zoneName': 'Iñaquito',
  'distanceKm': ?distanceKm,
  'minPricePerHourCents': minCents,
  'maxPricePerHourCents': maxCents,
  'currency': 'USD',
  'coverPhotoUrl':
      'https://$subdomain.playtodoo.com/api/v1/public/complex/photos/p1',
};

void main() {
  late FakeApiHost host;
  late HttpPublicCatalog catalog;

  setUp(() async {
    host = await FakeApiHost.start();
    catalog = HttpPublicCatalog(apiBaseUrl: host.apiBaseUrl);
  });

  tearDown(() => host.close());

  group('searchNearby', () {
    test('sends the point and the page to the global host, without '
        'credentials', () async {
      host.answer(_nearby, {
        'radiusKm': 10,
        'radiusExpanded': false,
        'page': 1,
        'size': 5,
        'total': 0,
        'complexes': <Object?>[],
      });

      await catalog.searchNearby(
        from: const GeoPoint(latitude: -0.1807, longitude: -78.4678),
        page: 1,
        size: 5,
      );

      final request = host.requests.single;
      expect(request.method, 'GET');
      expect(request.uri.queryParameters, {
        'lat': '-0.1807',
        'lon': '-78.4678',
        'page': '1',
        'size': '5',
      });
      expect(request.headers.value(HttpHeaders.authorizationHeader), isNull);
    });

    test('maps the page, the widened radius and every card', () async {
      host.answer(_nearby, {
        'radiusKm': 15,
        'radiusExpanded': true,
        'page': 0,
        'size': 20,
        'total': 2,
        'complexes': [
          _card(distanceKm: 1),
          _card(
            subdomain: 'cancha-norte',
            minCents: null,
            maxCents: null,
            distanceKm: 12.4,
          ),
        ],
      });

      final page = await catalog.searchNearby(
        from: const GeoPoint(latitude: 0, longitude: 0),
        page: 0,
      );

      expect(page.radiusKm, 15);
      expect(page.radiusExpanded, isTrue);
      expect(page.total, 2);
      final [first, second] = page.complexes;
      expect(first.subdomain, 'canchas-el-sol');
      expect(first.zoneName, 'Iñaquito');
      expect(first.cityName, 'Quito');
      expect(first.distanceKm, 1.0);
      expect(first.priceRange?.minCents, 2500);
      expect(first.priceRange?.maxCents, 4000);
      expect(first.priceRange?.currency, 'USD');
      expect(second.priceRange, isNull);
      expect(second.distanceKm, 12.4);
    });

    final answersOutsideTheContract = <String, void Function(FakeApiHost)>{
      'a 400 problem': (host) =>
          host.answerProblem(_nearby, HttpStatus.badRequest, 'INVALID_REQUEST'),
      'a proxy page': (host) =>
          host.answerText(_nearby, HttpStatus.badGateway, '<html></html>'),
      'a 200 without the radius': (host) => host.answer(_nearby, {
        'page': 0,
        'total': 0,
        'complexes': <Object?>[],
      }),
      'a card without its name': (host) => host.answer(_nearby, {
        'radiusKm': 10,
        'radiusExpanded': false,
        'page': 0,
        'total': 1,
        'complexes': [
          {..._card(distanceKm: 1)}..remove('name'),
        ],
      }),
    };
    answersOutsideTheContract.forEach((description, answer) {
      test('reports $description as a failed search', () async {
        answer(host);

        await expectLater(
          catalog.searchNearby(
            from: const GeoPoint(latitude: 0, longitude: 0),
            page: 0,
          ),
          throwsA(isA<ComplexSearchFailure>()),
        );
      });
    });

    test('reports a refused connection as a failed search', () async {
      final unreachable = HttpPublicCatalog(apiBaseUrl: host.apiBaseUrl);
      await host.close();

      await expectLater(
        unreachable.searchNearby(
          from: const GeoPoint(latitude: 0, longitude: 0),
          page: 0,
        ),
        throwsA(isA<ComplexSearchFailure>()),
      );
    });
  });

  group('listByZone', () {
    test('lists the complexes of the zone without distance', () async {
      host.answer(_byZone, {
        'page': 0,
        'size': 20,
        'total': 1,
        'complexes': [_card()],
      });

      final page = await catalog.listByZone(zoneId: 'zone-1', page: 0);

      expect(host.requests.single.uri.queryParameters['zoneId'], 'zone-1');
      expect(page.total, 1);
      expect(page.complexes.single.distanceKm, isNull);
    });

    test('maps 404 ZONE_NOT_FOUND to a zone no longer active', () async {
      host.answerProblem(_byZone, HttpStatus.notFound, 'ZONE_NOT_FOUND');

      await expectLater(
        catalog.listByZone(zoneId: 'zone-1', page: 0),
        throwsA(isA<ZoneNotFound>()),
      );
    });

    test('reports a 404 of another kind as a failed search', () async {
      host.answerText(_byZone, HttpStatus.notFound, 'Not Found');

      await expectLater(
        catalog.listByZone(zoneId: 'zone-1', page: 0),
        throwsA(isA<ComplexSearchFailure>()),
      );
    });
  });

  group('suggestZones', () {
    test('sends the text and maps every suggestion', () async {
      host.answer(_suggestions, {
        'suggestions': [
          {'zoneId': 'z1', 'cityId': 'c1', 'label': 'Iñaquito, Quito'},
        ],
      });

      final suggestions = await catalog.suggestZones('iñaq');

      expect(host.requests.single.uri.queryParameters['text'], 'iñaq');
      expect(suggestions.single.zoneId, 'z1');
      expect(suggestions.single.cityId, 'c1');
      expect(suggestions.single.label, 'Iñaquito, Quito');
    });

    test('answers an empty list when no zone matches', () async {
      host.answer(_suggestions, {'suggestions': <Object?>[]});

      expect(await catalog.suggestZones('zzz'), isEmpty);
    });

    test('reports an error answer as failed suggestions', () async {
      host.answerProblem(
        _suggestions,
        HttpStatus.badRequest,
        'INVALID_REQUEST',
      );

      await expectLater(
        catalog.suggestZones('a'),
        throwsA(isA<ZoneSuggestionsFailure>()),
      );
    });
  });
}
