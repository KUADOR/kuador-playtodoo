import 'package:flutter_test/flutter_test.dart';
import 'package:playtodoo/features/complex_search/data/in_memory_public_catalog.dart';
import 'package:playtodoo/features/complex_search/domain/complex_search_api.dart';
import 'package:playtodoo/features/complex_search/domain/zone_suggestions_api.dart';

import '../complex_search_test_support.dart';

void main() {
  group('searchNearby', () {
    test('lists complexes by ascending distance within 10 km', () async {
      final catalog = catalogOf([
        for (var i = 0; i < 10; i++) complexAt('c$i', 9.0 - i * 0.5),
        complexAt('far', 12),
      ]);

      final page = await catalog.searchNearby(from: player, page: 0);

      expect(page.radiusKm, 10);
      expect(page.radiusExpanded, isFalse);
      expect(page.total, 10);
      final distances = page.complexes.map((c) => c.distanceKm!).toList();
      expect(distances, orderedEquals([...distances]..sort()));
      expect(page.complexes.map((c) => c.subdomain), isNot(contains('far')));
    });

    test('widens to 15 km with fewer than 10, never further', () async {
      final catalog = catalogOf([
        complexAt('near', 2),
        complexAt('widened', 13),
        complexAt('too-far', 16),
      ]);

      final page = await catalog.searchNearby(from: player, page: 0);

      expect(page.radiusKm, 15);
      expect(page.radiusExpanded, isTrue);
      expect(page.complexes.map((c) => c.subdomain), ['near', 'widened']);
    });

    test('orders ties in distance by subdomain', () async {
      final catalog = catalogOf([complexAt('b', 3), complexAt('a', 3)]);

      final page = await catalog.searchNearby(from: player, page: 0);

      expect(page.complexes.map((c) => c.subdomain), ['a', 'b']);
    });

    test('pages the results', () async {
      final catalog = catalogOf([
        for (var i = 1; i <= 5; i++) complexAt('c$i', i.toDouble()),
      ]);

      final second = await catalog.searchNearby(from: player, page: 1, size: 2);

      expect(second.total, 5);
      expect(second.complexes.map((c) => c.subdomain), ['c3', 'c4']);
    });

    test('fails as a search failure when offline', () {
      final catalog = catalogOf([])..isOffline = true;

      expect(
        catalog.searchNearby(from: player, page: 0),
        throwsA(isA<ComplexSearchFailure>()),
      );
    });
  });

  group('listByZone', () {
    test('lists the complexes of the zone by name, without distance', () async {
      final catalog = catalogOf([
        complexAt('z', 1, name: 'Zeta'),
        complexAt('a', 2, name: 'Alfa'),
        complexAt('other', 1, zone: ponceano),
      ]);

      final page = await catalog.listByZone(zoneId: inaquito.id, page: 0);

      expect(page.complexes.map((c) => c.name), ['Alfa', 'Zeta']);
      expect(page.complexes.every((c) => c.distanceKm == null), isTrue);
    });

    test('answers zone not found for an unknown zone', () {
      expect(
        catalogOf([]).listByZone(zoneId: 'unknown', page: 0),
        throwsA(isA<ZoneNotFound>()),
      );
    });
  });

  group('suggestZones', () {
    test('matches without diacritics and labels zone and city', () async {
      final catalog = catalogOf([complexAt('a', 1)]);

      final suggestions = await catalog.suggestZones('inaq');

      expect(suggestions.single.label, 'Iñaquito, Quito');
      expect(suggestions.single.zoneId, inaquito.id);
    });

    test('offers only zones with a visible complex', () async {
      final catalog = catalogOf([complexAt('a', 1)]);

      expect(await catalog.suggestZones('ponce'), isEmpty);
    });

    test('puts prefix matches first and keeps at most 8', () async {
      final zones = [
        for (var i = 0; i < 10; i++)
          CatalogZone(
            id: 'z$i',
            cityId: 'city',
            name: i == 9 ? 'Sol' : 'El Sol $i',
            cityName: 'Quito',
          ),
      ];
      final catalog = catalogOf([
        for (final zone in zones) complexAt(zone.id, 1, zone: zone),
      ], zones: zones);

      final suggestions = await catalog.suggestZones('sol');

      expect(suggestions, hasLength(ZoneSuggestionsApi.maxSuggestions));
      expect(suggestions.first.label, 'Sol, Quito');
    });

    test('fails as a suggestions failure when offline', () {
      final catalog = catalogOf([])..isOffline = true;

      expect(
        catalog.suggestZones('quito'),
        throwsA(isA<ZoneSuggestionsFailure>()),
      );
    });
  });
}
