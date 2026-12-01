import 'dart:math' as math;

import 'package:flutter/foundation.dart';

import '../domain/complex_search_api.dart';
import '../domain/complex_summary.dart';
import '../domain/zone_suggestions_api.dart';

/// A zone of the location catalog, with the name of its city.
@immutable
class CatalogZone {
  const CatalogZone({
    required this.id,
    required this.cityId,
    required this.name,
    required this.cityName,
  });

  final String id;
  final String cityId;
  final String name;
  final String cityName;
}

/// A visible complex of the global catalog.
@immutable
class CatalogComplex {
  const CatalogComplex({
    required this.subdomain,
    required this.name,
    required this.address,
    required this.zone,
    required this.location,
    required this.priceRange,
    required this.coverPhotoUrl,
  });

  final String subdomain;
  final String name;
  final String address;
  final CatalogZone zone;
  final GeoPoint location;
  final HourlyPriceRange? priceRange;
  final String coverPhotoUrl;

  ComplexSummary toSummary({double? distanceKm}) => ComplexSummary(
    subdomain: subdomain,
    name: name,
    address: address,
    cityName: zone.cityName,
    zoneName: zone.name,
    priceRange: priceRange,
    coverPhotoUrl: coverPhotoUrl,
    distanceKm: distanceKm,
  );
}

/// Mock of the global catalog behind the «Search» tag of
/// `contracts/public-complexes.openapi.yaml` and the zone suggestions of
/// `contracts/locations.openapi.yaml`, used until the app talks to the real
/// `api`. It keeps the contract rules: 10 km widened to 15 km when fewer than
/// 10 complexes are found, ties ordered by subdomain, zones ordered by name,
/// and at most 8 suggestions of zones with a visible complex, prefix matches
/// first.
class InMemoryPublicCatalog implements ComplexSearchApi, ZoneSuggestionsApi {
  InMemoryPublicCatalog({
    required List<CatalogComplex> complexes,
    required List<CatalogZone> zones,
    this.latency = Duration.zero,
  }) : _complexes = List.unmodifiable(complexes),
       _zones = List.unmodifiable(zones);

  static const int defaultRadiusKm = 10;
  static const int expandedRadiusKm = 15;
  static const int minimumResults = 10;
  static const double _earthRadiusKm = 6371.0088;
  static const int _distanceDecimals = 2;

  /// Delay of every answer, to see the loading states while trying the app.
  final Duration latency;

  final List<CatalogComplex> _complexes;
  final List<CatalogZone> _zones;

  /// Makes the next calls fail as if the device were offline.
  bool isOffline = false;

  /// Number of calls answered, to check that stale answers are ignored.
  int callCount = 0;

  @override
  Future<NearbyComplexPage> searchNearby({
    required GeoPoint from,
    required int page,
    int size = ComplexSearchApi.defaultPageSize,
  }) async {
    await _respond(ComplexSearchFailure.new);
    final byDistance =
        [
          for (final complex in _complexes)
            (complex: complex, km: _roundedKm(from, complex.location)),
        ]..sort((a, b) {
          final byKm = a.km.compareTo(b.km);
          return byKm != 0
              ? byKm
              : a.complex.subdomain.compareTo(b.complex.subdomain);
        });
    final withinDefault = byDistance.where((e) => e.km <= defaultRadiusKm);
    final radiusExpanded = withinDefault.length < minimumResults;
    final radiusKm = radiusExpanded ? expandedRadiusKm : defaultRadiusKm;
    final found = [
      for (final entry in byDistance)
        if (entry.km <= radiusKm) entry.complex.toSummary(distanceKm: entry.km),
    ];
    return NearbyComplexPage(
      complexes: _pageOf(found, page, size),
      page: page,
      total: found.length,
      radiusKm: radiusKm,
      radiusExpanded: radiusExpanded,
    );
  }

  @override
  Future<ComplexPage> listByZone({
    required String zoneId,
    required int page,
    int size = ComplexSearchApi.defaultPageSize,
  }) async {
    await _respond(ComplexSearchFailure.new);
    if (!_zones.any((zone) => zone.id == zoneId)) throw const ZoneNotFound();
    final found = [
      for (final complex in _complexes)
        if (complex.zone.id == zoneId) complex.toSummary(),
    ]..sort((a, b) => a.name.compareTo(b.name));
    return ComplexPage(
      complexes: _pageOf(found, page, size),
      page: page,
      total: found.length,
    );
  }

  @override
  Future<List<ZoneSuggestion>> suggestZones(String text) async {
    await _respond(ZoneSuggestionsFailure.new);
    final query = normalizeSearchText(text.trim());
    if (query.length < ZoneSuggestionsApi.minTextLength) {
      throw ArgumentError.value(
        text,
        'text',
        'Shorter than the contract allows',
      );
    }
    final zonesWithComplexes = {for (final c in _complexes) c.zone.id};
    final candidates = _zones.where((z) => zonesWithComplexes.contains(z.id));
    bool startsWith(CatalogZone z) =>
        normalizeSearchText(z.name).startsWith(query) ||
        normalizeSearchText(z.cityName).startsWith(query);
    bool contains(CatalogZone z) =>
        normalizeSearchText(z.name).contains(query) ||
        normalizeSearchText(z.cityName).contains(query);
    int byNames(CatalogZone a, CatalogZone b) {
      final byZone = a.name.compareTo(b.name);
      return byZone != 0 ? byZone : a.cityName.compareTo(b.cityName);
    }

    final prefixed = candidates.where(startsWith).toList()..sort(byNames);
    final others =
        candidates.where((z) => !startsWith(z) && contains(z)).toList()
          ..sort(byNames);
    return [
      for (final zone in [
        ...prefixed,
        ...others,
      ].take(ZoneSuggestionsApi.maxSuggestions))
        ZoneSuggestion(
          zoneId: zone.id,
          cityId: zone.cityId,
          label: '${zone.name}, ${zone.cityName}',
        ),
    ];
  }

  Future<void> _respond(Exception Function() failure) async {
    await Future<void>.delayed(latency);
    callCount++;
    if (isOffline) throw failure();
  }

  static List<ComplexSummary> _pageOf(
    List<ComplexSummary> all,
    int page,
    int size,
  ) => all.skip(page * size).take(size).toList();

  /// Great-circle distance, rounded to two decimals as the api does.
  static double _roundedKm(GeoPoint a, GeoPoint b) {
    double radians(double degrees) => degrees * math.pi / 180;
    final dLat = radians(b.latitude - a.latitude);
    final dLon = radians(b.longitude - a.longitude);
    final h =
        math.pow(math.sin(dLat / 2), 2) +
        math.cos(radians(a.latitude)) *
            math.cos(radians(b.latitude)) *
            math.pow(math.sin(dLon / 2), 2);
    final km = 2 * _earthRadiusKm * math.asin(math.sqrt(h));
    return double.parse(km.toStringAsFixed(_distanceDecimals));
  }
}

const Map<String, String> _withoutDiacritics = {
  'á': 'a',
  'é': 'e',
  'í': 'i',
  'ó': 'o',
  'ú': 'u',
  'ü': 'u',
  'ñ': 'n',
};

/// Lower case and without diacritics, as the api stores the search names:
/// «inaq» matches «Iñaquito».
String normalizeSearchText(String text) => text
    .toLowerCase()
    .split('')
    .map((char) => _withoutDiacritics[char] ?? char)
    .join();
