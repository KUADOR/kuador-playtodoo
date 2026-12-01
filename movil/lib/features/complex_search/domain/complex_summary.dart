import 'package:flutter/foundation.dart';

/// A point on Earth in decimal degrees.
@immutable
class GeoPoint {
  const GeoPoint({required this.latitude, required this.longitude});

  final double latitude;
  final double longitude;
}

/// Lowest and highest price per hour of the active courts of a complex, in
/// cents of [currency] (`ComplexCardFields` of
/// `contracts/public-complexes.openapi.yaml`).
@immutable
class HourlyPriceRange {
  const HourlyPriceRange({
    required this.minCents,
    required this.maxCents,
    required this.currency,
  });

  final int minCents;
  final int maxCents;

  /// ISO 4217 code. Always `USD` in the MVP.
  final String currency;

  /// Every court has the same price: a single price is shown, not a range.
  bool get isSinglePrice => minCents == maxCents;
}

/// A visible complex as listed by the search (`ComplexCard` and
/// `NearbyComplexCard` of `contracts/public-complexes.openapi.yaml`).
@immutable
class ComplexSummary {
  const ComplexSummary({
    required this.subdomain,
    required this.name,
    required this.address,
    required this.cityName,
    required this.zoneName,
    required this.priceRange,
    required this.coverPhotoUrl,
    this.distanceKm,
  });

  /// Opens the complex on `{subdomain}.playtodoo.com`.
  final String subdomain;
  final String name;
  final String address;
  final String cityName;
  final String zoneName;

  /// Null when no court has a price yet.
  final HourlyPriceRange? priceRange;
  final String coverPhotoUrl;

  /// Only in the search of nearby complexes.
  final double? distanceKm;
}

/// A page of complexes (`ZoneComplexesPage`).
@immutable
class ComplexPage {
  const ComplexPage({
    required this.complexes,
    required this.page,
    required this.total,
  });

  final List<ComplexSummary> complexes;

  /// Zero-based page number.
  final int page;

  /// Complexes over every page.
  final int total;
}

/// A page of nearby complexes (`NearbyComplexesPage`): it also tells whether
/// the radius widened from 10 km to 15 km.
@immutable
class NearbyComplexPage extends ComplexPage {
  const NearbyComplexPage({
    required super.complexes,
    required super.page,
    required super.total,
    required this.radiusKm,
    required this.radiusExpanded,
  });

  final int radiusKm;
  final bool radiusExpanded;
}
