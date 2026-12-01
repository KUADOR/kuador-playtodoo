import 'dart:io';

import '../../../shared/data/json_http_client.dart';
import '../domain/complex_search_api.dart';
import '../domain/complex_summary.dart';
import '../domain/zone_suggestions_api.dart';

/// The search of complexes (tag «Search» of
/// `contracts/public-complexes.openapi.yaml`) and the zone suggestions of
/// `contracts/locations.openapi.yaml` over HTTP, on the global host of the
/// api. Both read the global catalog only and need no session.
///
/// The position of the player travels in the query and is never logged nor
/// kept (ADR-008, D11).
class HttpPublicCatalog implements ComplexSearchApi, ZoneSuggestionsApi {
  HttpPublicCatalog({required this.apiBaseUrl, JsonHttpClient? client})
    : _client = client ?? JsonHttpClient();

  static const String _nearbyPath = '/public/complexes/nearby';
  static const String _byZonePath = '/public/complexes/by-zone';
  static const String _suggestionsPath = '/public/locations/zones/suggestions';
  static const String _zoneNotFound = 'ZONE_NOT_FOUND';

  /// Global api, for example `https://api.playtodoo.com/api/v1`.
  final Uri apiBaseUrl;

  final JsonHttpClient _client;

  @override
  Future<NearbyComplexPage> searchNearby({
    required GeoPoint from,
    required int page,
    int size = ComplexSearchApi.defaultPageSize,
  }) async {
    final answer = await _search(_nearbyPath, {
      'lat': '${from.latitude}',
      'lon': '${from.longitude}',
      ..._pageQuery(page, size),
    });
    return switch (answer.object) {
      {
        'radiusKm': int radiusKm,
        'radiusExpanded': bool radiusExpanded,
        'page': int page,
        'total': int total,
        'complexes': List<Object?> complexes,
      } =>
        NearbyComplexPage(
          complexes: _summariesOf(complexes),
          page: page,
          total: total,
          radiusKm: radiusKm,
          radiusExpanded: radiusExpanded,
        ),
      _ => throw const ComplexSearchFailure(),
    };
  }

  @override
  Future<ComplexPage> listByZone({
    required String zoneId,
    required int page,
    int size = ComplexSearchApi.defaultPageSize,
  }) async {
    final answer = await _search(_byZonePath, {
      'zoneId': zoneId,
      ..._pageQuery(page, size),
    });
    return switch (answer.object) {
      {
        'page': int page,
        'total': int total,
        'complexes': List<Object?> complexes,
      } =>
        ComplexPage(
          complexes: _summariesOf(complexes),
          page: page,
          total: total,
        ),
      _ => throw const ComplexSearchFailure(),
    };
  }

  @override
  Future<List<ZoneSuggestion>> suggestZones(String text) async {
    final JsonAnswer answer;
    try {
      answer = await _client.get(
        apiUri(apiBaseUrl, _suggestionsPath, {'text': text}),
      );
    } on JsonHttpFailure {
      throw const ZoneSuggestionsFailure();
    }
    final suggestions = answer.isOk ? (answer.object?['suggestions']) : null;
    if (suggestions is! List<Object?>) throw const ZoneSuggestionsFailure();
    return [
      for (final suggestion in suggestions)
        switch (suggestion) {
          {
            'zoneId': String zoneId,
            'cityId': String cityId,
            'label': String label,
          } =>
            ZoneSuggestion(zoneId: zoneId, cityId: cityId, label: label),
          _ => throw const ZoneSuggestionsFailure(),
        },
    ];
  }

  /// An answer of the search that is `200`; `404 ZONE_NOT_FOUND` throws
  /// [ZoneNotFound] and anything else [ComplexSearchFailure].
  Future<JsonAnswer> _search(String path, Map<String, String> query) async {
    final JsonAnswer answer;
    try {
      answer = await _client.get(apiUri(apiBaseUrl, path, query));
    } on JsonHttpFailure {
      throw const ComplexSearchFailure();
    }
    if (answer.isOk) return answer;
    if (answer.statusCode == HttpStatus.notFound &&
        answer.problemCode == _zoneNotFound) {
      throw const ZoneNotFound();
    }
    throw const ComplexSearchFailure();
  }

  static Map<String, String> _pageQuery(int page, int size) => {
    'page': '$page',
    'size': '$size',
  };

  static List<ComplexSummary> _summariesOf(List<Object?> complexes) => [
    for (final complex in complexes) _summaryOf(complex),
  ];

  /// `ComplexCard` and `NearbyComplexCard`: `distanceKm` only comes in the
  /// search of nearby complexes.
  static ComplexSummary _summaryOf(Object? json) => switch (json) {
    {
      'subdomain': String subdomain,
      'name': String name,
      'address': String address,
      'cityName': String cityName,
      'zoneName': String zoneName,
      'minPricePerHourCents': int? minCents,
      'maxPricePerHourCents': int? maxCents,
      'currency': String currency,
      'coverPhotoUrl': String coverPhotoUrl,
    } =>
      ComplexSummary(
        subdomain: subdomain,
        name: name,
        address: address,
        cityName: cityName,
        zoneName: zoneName,
        priceRange: minCents == null || maxCents == null
            ? null
            : HourlyPriceRange(
                minCents: minCents,
                maxCents: maxCents,
                currency: currency,
              ),
        coverPhotoUrl: coverPhotoUrl,
        distanceKm: switch (json['distanceKm']) {
          final num distance => distance.toDouble(),
          _ => null,
        },
      ),
    _ => throw const ComplexSearchFailure(),
  };
}
