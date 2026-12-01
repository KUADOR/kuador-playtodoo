import 'package:flutter/foundation.dart';

/// A zone of the location catalog offered while the player types
/// (`ZoneSuggestion` of `contracts/locations.openapi.yaml`).
@immutable
class ZoneSuggestion {
  const ZoneSuggestion({
    required this.zoneId,
    required this.cityId,
    required this.label,
  });

  final String zoneId;
  final String cityId;

  /// Zone and city, for example «Iñaquito, Quito».
  final String label;
}

/// The suggestions could not be loaded.
class ZoneSuggestionsFailure implements Exception {
  const ZoneSuggestionsFailure();

  @override
  String toString() => 'ZoneSuggestionsFailure';
}

/// `GET /public/locations/zones/suggestions` (`suggestZones`) of
/// `contracts/locations.openapi.yaml`, on the global host.
abstract interface class ZoneSuggestionsApi {
  /// The api answers `400` below this length, so the app does not ask.
  static const int minTextLength = 2;

  /// The api never answers more than this.
  static const int maxSuggestions = 8;

  /// Zones matching [text]; empty when none matches. Free text is never
  /// searched. Throws [ZoneSuggestionsFailure].
  Future<List<ZoneSuggestion>> suggestZones(String text);
}
