import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:playtodoo/features/complex_search/data/in_memory_public_catalog.dart';
import 'package:playtodoo/features/complex_search/domain/complex_search_api.dart';
import 'package:playtodoo/features/complex_search/domain/complex_summary.dart';
import 'package:playtodoo/features/complex_search/domain/player_location.dart';
import 'package:playtodoo/features/complex_search/presentation/complex_search_text.dart';
import 'package:playtodoo/features/complex_search/presentation/nearby_screen.dart';
import 'package:playtodoo/features/complex_search/presentation/zone_search_screen.dart';
import 'package:playtodoo/shared/ui/app_complex_card.dart';

import '../complex_search_test_support.dart';

const Duration _latency = Duration(milliseconds: 300);

Future<List<ComplexSummary>> _pumpNearby(
  WidgetTester tester, {
  required InMemoryPublicCatalog catalog,
  required FakePlayerLocation location,
  int pageSize = 20,
}) async {
  final selected = <ComplexSummary>[];
  await pumpPhone(
    tester,
    NearbyScreen(
      searchApi: catalog,
      suggestionsApi: catalog,
      location: location,
      pageSize: pageSize,
      onComplexSelected: (_, complex) => selected.add(complex),
    ),
  );
  await tester.pump();
  return selected;
}

List<String> _cardNames(WidgetTester tester) => tester
    .widgetList<AppComplexCard>(find.byType(AppComplexCard))
    .map((card) => card.name)
    .toList();

void main() {
  testWidgets('with permission, lists nearby complexes by distance', (
    tester,
  ) async {
    final catalog = catalogOf([
      for (var i = 1; i <= 10; i++)
        complexAt('c$i', 10.0 - i * 0.5, name: 'Complejo $i'),
    ]);

    final selected = await _pumpNearby(
      tester,
      catalog: catalog,
      location: FakePlayerLocation(),
    );
    await tester.pumpAndSettle();

    expect(find.text(ComplexSearchText.nearbyTitle), findsOneWidget);
    expect(_cardNames(tester).take(2), ['Complejo 10', 'Complejo 9']);
    expect(find.text('a 5,0 km'), findsOneWidget);
    expect(find.text(r'$25,00 – $40,00 / hora'), findsWidgets);
    expect(find.text(ComplexSearchText.radiusExpanded), findsNothing);

    await tester.tap(find.byType(AppComplexCard).first);
    expect(selected.single.subdomain, 'c10');
  });

  testWidgets('shows skeletons while it searches', (tester) async {
    final handle = tester.ensureSemantics();
    final catalog = catalogOf([complexAt('a', 1)], latency: _latency);

    await _pumpNearby(tester, catalog: catalog, location: FakePlayerLocation());

    expect(find.byType(AppComplexCardSkeleton), findsNWidgets(3));
    expect(
      find.bySemanticsLabel(ComplexSearchText.searchingNearby),
      findsOneWidget,
    );
    await tester.pump(_latency);
    expect(find.byType(AppComplexCard), findsOneWidget);
    handle.dispose();
  });

  testWidgets('tells when the radius widened to 15 km', (tester) async {
    final catalog = catalogOf([complexAt('near', 2), complexAt('far', 13)]);

    await _pumpNearby(tester, catalog: catalog, location: FakePlayerLocation());
    await tester.pumpAndSettle();

    expect(find.text(ComplexSearchText.radiusExpanded), findsOneWidget);
    expect(find.text('a 13,0 km'), findsOneWidget);
  });

  testWidgets('a single price is shown without range', (tester) async {
    final catalog = catalogOf([
      complexAt(
        'a',
        1,
        prices: const HourlyPriceRange(
          minCents: 3000,
          maxCents: 3000,
          currency: 'USD',
        ),
      ),
    ]);

    await _pumpNearby(tester, catalog: catalog, location: FakePlayerLocation());
    await tester.pumpAndSettle();

    expect(find.text(r'$30,00 / hora'), findsOneWidget);
  });

  testWidgets('empty: offers the search by city or zone', (tester) async {
    final catalog = catalogOf([complexAt('far', 30)]);

    await _pumpNearby(tester, catalog: catalog, location: FakePlayerLocation());
    await tester.pumpAndSettle();

    expect(find.text(ComplexSearchText.nearbyEmpty), findsOneWidget);
    await tester.tap(find.text(ComplexSearchText.searchByZone).last);
    await tester.pumpAndSettle();
    expect(find.byType(ZoneSearchScreen), findsOneWidget);
  });

  testWidgets('error: retries the search', (tester) async {
    final catalog = catalogOf([complexAt('a', 1)])..isOffline = true;

    await _pumpNearby(tester, catalog: catalog, location: FakePlayerLocation());
    await tester.pumpAndSettle();
    expect(find.text(ComplexSearchText.nearbyFailed), findsOneWidget);

    catalog.isOffline = false;
    await tester.tap(find.text(ComplexSearchText.retry));
    await tester.pumpAndSettle();
    expect(find.byType(AppComplexCard), findsOneWidget);
  });

  testWidgets('loads the next page when scrolled to the end', (tester) async {
    final catalog = catalogOf([
      for (var i = 1; i <= 12; i++) complexAt('c$i', i * 0.5),
    ]);

    await _pumpNearby(
      tester,
      catalog: catalog,
      location: FakePlayerLocation(),
      pageSize: 5,
    );
    await tester.pumpAndSettle();
    await tester.dragUntilVisible(
      find.text('Complejo c12'),
      find.byType(Scrollable),
      const Offset(0, -300),
    );
    await tester.pumpAndSettle();

    expect(find.text('Complejo c12'), findsOneWidget);
  });

  testWidgets('a failed next page keeps the list and can be retried', (
    tester,
  ) async {
    final catalog = _NextPagesFail([
      for (var i = 1; i <= 4; i++) complexAt('c$i', i.toDouble()),
    ]);

    await _pumpNearby(
      tester,
      catalog: catalog,
      location: FakePlayerLocation(),
      pageSize: 2,
    );
    await tester.pumpAndSettle();

    expect(
      find.text(ComplexSearchText.loadMoreFailed, skipOffstage: false),
      findsOneWidget,
    );
    expect(find.byType(AppComplexCard), findsNWidgets(2));

    catalog.failNextPages = false;
    await tester.scrollUntilVisible(
      find.text(ComplexSearchText.retry),
      200,
      scrollable: find.byType(Scrollable).first,
    );
    await tester.tap(find.text(ComplexSearchText.retry));
    await tester.pumpAndSettle();
    expect(find.text(ComplexSearchText.loadMoreFailed), findsNothing);
    await tester.scrollUntilVisible(
      find.text('Complejo c4'),
      200,
      scrollable: find.byType(Scrollable).first,
    );
    expect(find.text('Complejo c4'), findsOneWidget);
  });

  group('location', () {
    testWidgets('explains the use before asking for the permission', (
      tester,
    ) async {
      final location = FakePlayerLocation(
        status: LocationPermissionStatus.notGranted,
        afterRequest: LocationPermissionStatus.granted,
      );

      await _pumpNearby(
        tester,
        catalog: catalogOf([complexAt('a', 1)]),
        location: location,
      );

      expect(find.text(ComplexSearchText.introTitle), findsOneWidget);
      expect(location.requestCount, 0);

      await tester.tap(find.text(ComplexSearchText.useMyLocation));
      await tester.pumpAndSettle();
      expect(location.requestCount, 1);
      expect(find.byType(AppComplexCard), findsOneWidget);
    });

    testWidgets('a denied permission opens the search by city or zone', (
      tester,
    ) async {
      final location = FakePlayerLocation(
        status: LocationPermissionStatus.notGranted,
      );

      await _pumpNearby(tester, catalog: catalogOf([]), location: location);
      await tester.tap(find.text(ComplexSearchText.useMyLocation));
      await tester.pumpAndSettle();

      expect(find.byType(ZoneSearchScreen), findsOneWidget);
      expect(find.byType(SnackBar), findsNothing);
    });

    testWidgets('a blocked permission points to the settings', (tester) async {
      final location = FakePlayerLocation(
        status: LocationPermissionStatus.blocked,
      );

      await _pumpNearby(tester, catalog: catalogOf([]), location: location);

      expect(find.text(ComplexSearchText.permissionBlocked), findsOneWidget);
      await tester.tap(find.text(ComplexSearchText.openSettings));
      expect(location.appSettingsOpened, 1);
    });

    testWidgets('location turned off: offers to turn it on', (tester) async {
      final location = FakePlayerLocation(
        positionError: const LocationServiceDisabled(),
      );

      await _pumpNearby(
        tester,
        catalog: catalogOf([complexAt('a', 1)]),
        location: location,
      );
      await tester.pumpAndSettle();

      expect(find.text(ComplexSearchText.locationOff), findsOneWidget);
      await tester.tap(find.text(ComplexSearchText.turnLocationOn));
      expect(location.locationSettingsOpened, 1);
      expect(find.text(ComplexSearchText.searchByZone), findsWidgets);
    });

    testWidgets('position not found: retries', (tester) async {
      final location = FakePlayerLocation(
        positionError: const LocationUnavailable(),
      );

      await _pumpNearby(
        tester,
        catalog: catalogOf([complexAt('a', 1)]),
        location: location,
      );
      await tester.pumpAndSettle();
      expect(find.text(ComplexSearchText.locationUnavailable), findsOneWidget);

      location.positionError = null;
      await tester.tap(find.text(ComplexSearchText.retry));
      await tester.pumpAndSettle();
      expect(find.byType(AppComplexCard), findsOneWidget);
    });

    testWidgets('«Usar mi ubicación» in M2 comes back to nearby results', (
      tester,
    ) async {
      final location = FakePlayerLocation(
        status: LocationPermissionStatus.notGranted,
      );

      await _pumpNearby(
        tester,
        catalog: catalogOf([complexAt('a', 1)]),
        location: location,
      );
      await tester.tap(find.text(ComplexSearchText.searchByZone));
      await tester.pumpAndSettle();

      location.afterRequest = LocationPermissionStatus.granted;
      await tester.tap(find.text(ComplexSearchText.useMyLocation));
      await tester.pumpAndSettle();

      expect(find.byType(ZoneSearchScreen), findsNothing);
      expect(find.byType(AppComplexCard), findsOneWidget);
    });
  });
}

/// Answers the first page and fails the next ones while [failNextPages].
class _NextPagesFail extends InMemoryPublicCatalog {
  _NextPagesFail(List<CatalogComplex> complexes)
    : super(complexes: complexes, zones: const [inaquito]);

  bool failNextPages = true;

  @override
  Future<NearbyComplexPage> searchNearby({
    required GeoPoint from,
    required int page,
    int size = ComplexSearchApi.defaultPageSize,
  }) async {
    if (page > 0 && failNextPages) throw const ComplexSearchFailure();
    return super.searchNearby(from: from, page: page, size: size);
  }
}
