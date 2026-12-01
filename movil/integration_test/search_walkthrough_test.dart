import 'package:flutter/foundation.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:integration_test/integration_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:playtodoo/app/player_search.dart';
import 'package:playtodoo/core/design/app_theme.dart';
import 'package:playtodoo/features/complex_detail/presentation/complex_detail_text.dart';
import 'package:playtodoo/features/complex_search/data/http_public_catalog.dart';
import 'package:playtodoo/features/complex_search/domain/complex_summary.dart';
import 'package:playtodoo/features/complex_search/domain/player_location.dart';
import 'package:playtodoo/features/complex_search/presentation/complex_search_text.dart';
import 'package:playtodoo/features/player_account/data/signed_out_player_session.dart';
import 'package:playtodoo/features/player_account/presentation/account_access.dart';
import 'package:playtodoo/shared/data/global_api_host.dart';

// The player journey against the real api (PLATODO-149), on the data that
// infra/local/e2e/search-walkthrough.sh leaves (see infra/local/e2e/README.md):
//   flutter drive --driver=test_driver/integration_test.dart \
//     --target=integration_test/search_walkthrough_test.dart \
//     --dart-define=PLAYTODOO_API_URL=http://api.localhost:8000/api/v1 \
//     --dart-define=PLAYTODOO_TENANT_URL_PATTERN=http://{subdomain}.localhost:8000 \
//     --dart-define=E2E_LAT=<player latitude> --dart-define=E2E_LON=<longitude> \
//     --dart-define="E2E_COMPLEX=<name of the nearest complex>"
// Everything goes through the HTTP adapters; only the position is fixed, so
// the system dialog of the location permission is not needed.

const String _latitude = String.fromEnvironment('E2E_LAT');
const String _longitude = String.fromEnvironment('E2E_LON');
const String _nearestComplex = String.fromEnvironment('E2E_COMPLEX');
const String _zoneText = String.fromEnvironment(
  'E2E_ZONE_TEXT',
  defaultValue: 'iñaqu',
);
const String _zoneLabel = String.fromEnvironment(
  'E2E_ZONE_LABEL',
  defaultValue: 'Iñaquito, Quito',
);
const String _unknownZoneText = 'zzzzqq';

const Duration _answerTimeout = Duration(seconds: 15);
const Duration _pollInterval = Duration(milliseconds: 100);

/// The permission is granted and the device is at the point of the run.
class _FixedLocation implements PlayerLocation {
  const _FixedLocation();

  @override
  Future<LocationPermissionStatus> checkPermission() async =>
      LocationPermissionStatus.granted;

  @override
  Future<LocationPermissionStatus> requestPermission() async =>
      LocationPermissionStatus.granted;

  @override
  Future<GeoPoint> currentPosition() async => GeoPoint(
    latitude: double.parse(_latitude),
    longitude: double.parse(_longitude),
  );

  @override
  Future<void> openAppSettings() async {}

  @override
  Future<void> openLocationSettings() async {}
}

void main() {
  final binding = IntegrationTestWidgetsFlutterBinding.ensureInitialized();

  Future<void> screenshot(WidgetTester tester, String name) async {
    await tester.pump(const Duration(milliseconds: 500));
    if (defaultTargetPlatform == TargetPlatform.android) {
      await binding.convertFlutterSurfaceToImage();
      await tester.pump();
    }
    await binding.takeScreenshot(name);
  }

  /// Waits for [finder]; when it never shows, the screen is kept to see why.
  Future<void> waitFor(WidgetTester tester, Finder finder) async {
    if (!await _pumpUntilFound(tester, finder)) {
      await screenshot(tester, 'movil-fallo-api');
    }
    expect(finder, findsWidgets);
  }

  testWidgets('the player finds complexes near and by zone and opens one, '
      'on the real api', (tester) async {
    final catalog = HttpPublicCatalog(apiBaseUrl: GlobalApiHost.baseUrl);
    Widget searchApp(Key key) => MaterialApp(
      key: key,
      theme: AppTheme.light(),
      home: PlayerSearch(
        searchApi: catalog,
        suggestionsApi: catalog,
        location: const _FixedLocation(),
        apisFor: PlayerSearch.liveApisFor,
        accountAccess: const AccountAccess(
          session: SignedOutPlayerSession(),
          openAccount: PlayerSearch.openPendingAccount,
        ),
      ),
    );
    await tester.pumpWidget(searchApp(UniqueKey()));

    // M1 · Cerca de ti (CA1, CA2, CA6).
    await waitFor(tester, find.text(_nearestComplex));
    expect(find.text(ComplexSearchText.radiusExpanded), findsOneWidget);
    expect(find.text(ComplexSearchText.priceUnavailable), findsWidgets);
    await screenshot(tester, 'movil-m1-cercanos-api');

    // M3 · detail of the nearest complex, read on its own host (CA12, CA18).
    await tester.ensureVisible(find.text(_nearestComplex).first);
    await tester.pump();
    await tester.tap(find.text(_nearestComplex).first);
    await waitFor(tester, find.text(ComplexDetailText.noCourts));
    expect(find.text(_nearestComplex), findsWidgets);
    await screenshot(tester, 'movil-m3-detalle-api');

    // A new search, from the top of «Cerca de ti».
    await tester.pumpWidget(searchApp(UniqueKey()));
    await waitFor(tester, find.text(ComplexSearchText.nearbyTitle));

    // M2 · suggestions of the catalog and the complexes of a zone (CA4, CA5).
    await tester.tap(find.text(ComplexSearchText.searchByZone).first);
    await waitFor(tester, find.text(ComplexSearchText.zoneFieldLabel));
    await tester.enterText(find.byType(TextField), _unknownZoneText);
    await waitFor(tester, find.text(ComplexSearchText.noSuggestions));
    await screenshot(tester, 'movil-m2-sin-sugerencias-api');
    await tester.enterText(find.byType(TextField), _zoneText);
    await waitFor(tester, find.text(_zoneLabel));
    await screenshot(tester, 'movil-m2-sugerencias-api');
    await tester.tap(find.text(_zoneLabel));
    // Every complex of the zone is listed by name, from every run on this
    // database: the title of the results is what this run can expect.
    await waitFor(tester, find.text('Complejos en $_zoneLabel'));
    expect(find.text(ComplexSearchText.priceUnavailable), findsWidgets);
    await screenshot(tester, 'movil-m2-resultados-api');
  });
}

/// The answer comes from the real api, so the test waits for it with real
/// time instead of a fixed number of frames. Skeletons animate while
/// loading, so it never waits for the frames to settle. Answers whether
/// [finder] showed.
Future<bool> _pumpUntilFound(WidgetTester tester, Finder finder) async {
  final deadline = DateTime.now().add(_answerTimeout);
  while (finder.evaluate().isEmpty && DateTime.now().isBefore(deadline)) {
    await tester.runAsync(() => Future<void>.delayed(_pollInterval));
    await tester.pump(_pollInterval);
  }
  return finder.evaluate().isNotEmpty;
}
