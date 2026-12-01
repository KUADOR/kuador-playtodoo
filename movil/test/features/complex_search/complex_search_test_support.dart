import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:playtodoo/core/design/app_theme.dart';
import 'package:playtodoo/features/complex_search/data/in_memory_public_catalog.dart';
import 'package:playtodoo/features/complex_search/domain/complex_summary.dart';
import 'package:playtodoo/features/complex_search/domain/player_location.dart';

const Size phoneSize = Size(390, 844);

/// The player point of the tests.
const GeoPoint player = GeoPoint(latitude: -0.1807, longitude: -78.4678);

/// About one kilometre of latitude, in degrees.
const double kmInDegrees = 0.009;

const CatalogZone inaquito = CatalogZone(
  id: 'zone-inaquito',
  cityId: 'city-quito',
  name: 'Iñaquito',
  cityName: 'Quito',
);
const CatalogZone ponceano = CatalogZone(
  id: 'zone-ponceano',
  cityId: 'city-quito',
  name: 'Ponceano',
  cityName: 'Quito',
);
const CatalogZone tarqui = CatalogZone(
  id: 'zone-tarqui',
  cityId: 'city-guayaquil',
  name: 'Tarqui',
  cityName: 'Guayaquil',
);

/// A complex [northKm] north of [player].
CatalogComplex complexAt(
  String subdomain,
  double northKm, {
  CatalogZone zone = inaquito,
  HourlyPriceRange? prices = const HourlyPriceRange(
    minCents: 2500,
    maxCents: 4000,
    currency: 'USD',
  ),
  String? name,
}) => CatalogComplex(
  subdomain: subdomain,
  name: name ?? 'Complejo $subdomain',
  address: 'Dirección $subdomain',
  zone: zone,
  location: GeoPoint(
    latitude: player.latitude + northKm * kmInDegrees,
    longitude: player.longitude,
  ),
  priceRange: prices,
  coverPhotoUrl: 'https://$subdomain.example.test/cover',
);

InMemoryPublicCatalog catalogOf(
  List<CatalogComplex> complexes, {
  List<CatalogZone> zones = const [inaquito, ponceano, tarqui],
  Duration latency = Duration.zero,
}) =>
    InMemoryPublicCatalog(complexes: complexes, zones: zones, latency: latency);

/// [PlayerLocation] driven by the test.
class FakePlayerLocation implements PlayerLocation {
  FakePlayerLocation({
    this.status = LocationPermissionStatus.granted,
    LocationPermissionStatus? afterRequest,
    this.positionError,
  }) : afterRequest = afterRequest ?? status;

  LocationPermissionStatus status;
  LocationPermissionStatus afterRequest;
  Exception? positionError;
  GeoPoint position = player;

  int requestCount = 0;
  int positionCount = 0;
  int appSettingsOpened = 0;
  int locationSettingsOpened = 0;

  @override
  Future<LocationPermissionStatus> checkPermission() async => status;

  @override
  Future<LocationPermissionStatus> requestPermission() async {
    requestCount++;
    status = afterRequest;
    return status;
  }

  @override
  Future<GeoPoint> currentPosition() async {
    positionCount++;
    final error = positionError;
    if (error != null) throw error;
    return position;
  }

  @override
  Future<void> openAppSettings() async => appSettingsOpened++;

  @override
  Future<void> openLocationSettings() async => locationSettingsOpened++;
}

/// Pumps [home] in the app theme on a phone-sized screen.
Future<void> pumpPhone(WidgetTester tester, Widget home) {
  tester.view
    ..devicePixelRatio = 1
    ..physicalSize = phoneSize;
  addTearDown(tester.view.reset);
  return tester.pumpWidget(MaterialApp(theme: AppTheme.light(), home: home));
}
