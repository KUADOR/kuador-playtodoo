import 'complex_summary.dart';

/// The search could not get an answer (no connection, or an answer outside
/// the contract). It says nothing about the complexes.
class ComplexSearchFailure implements Exception {
  const ComplexSearchFailure();

  @override
  String toString() => 'ComplexSearchFailure';
}

/// `404 ZONE_NOT_FOUND`: the zone does not exist or is no longer active.
class ZoneNotFound implements Exception {
  const ZoneNotFound();

  @override
  String toString() => 'ZoneNotFound';
}

/// Tag «Search» of `contracts/public-complexes.openapi.yaml`, served on the
/// global host: it reads the global catalog only, never a complex.
///
/// Every method throws [ComplexSearchFailure] when there is no valid answer.
abstract interface class ComplexSearchApi {
  /// Page size the contract applies by default.
  static const int defaultPageSize = 20;

  /// `GET /public/complexes/nearby` (`searchNearbyComplexes`): visible
  /// complexes ordered by ascending distance from [from].
  Future<NearbyComplexPage> searchNearby({
    required GeoPoint from,
    required int page,
    int size = defaultPageSize,
  });

  /// `GET /public/complexes/by-zone` (`listComplexesByZone`): visible
  /// complexes of a zone, ordered by name. Throws [ZoneNotFound].
  Future<ComplexPage> listByZone({
    required String zoneId,
    required int page,
    int size = defaultPageSize,
  });
}
