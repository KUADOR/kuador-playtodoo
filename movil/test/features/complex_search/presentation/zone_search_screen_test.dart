import 'dart:async';

import 'package:flutter/services.dart';
import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:playtodoo/features/complex_search/data/in_memory_public_catalog.dart';
import 'package:playtodoo/features/complex_search/domain/complex_summary.dart';
import 'package:playtodoo/features/complex_search/domain/player_location.dart';
import 'package:playtodoo/features/complex_search/domain/zone_suggestions_api.dart';
import 'package:playtodoo/features/complex_search/presentation/complex_search_text.dart';
import 'package:playtodoo/features/complex_search/presentation/zone_search_screen.dart';
import 'package:playtodoo/shared/ui/app_complex_card.dart';

import '../complex_search_test_support.dart';

const Duration _typing = ZoneSearchScreen.defaultTypingDelay;

Finder get _field => find.byType(TextField);

Future<List<ComplexSummary>> _pumpZoneSearch(
  WidgetTester tester, {
  required InMemoryPublicCatalog catalog,
  ZoneSuggestionsApi? suggestionsApi,
  FakePlayerLocation? location,
}) async {
  final selected = <ComplexSummary>[];
  await pumpPhone(
    tester,
    ZoneSearchScreen(
      searchApi: catalog,
      suggestionsApi: suggestionsApi ?? catalog,
      location: location ?? FakePlayerLocation(),
      onComplexSelected: (_, complex) => selected.add(complex),
    ),
  );
  return selected;
}

Future<void> _type(WidgetTester tester, String text) async {
  await tester.enterText(_field, text);
  await tester.pump(_typing);
  await tester.pump();
}

InMemoryPublicCatalog _quitoCatalog() => catalogOf([
  complexAt('el-sol', 1, name: 'Canchas El Sol'),
  complexAt('la-esquina', 2, name: 'Complejo La Esquina'),
  complexAt('norte', 12, zone: ponceano, name: 'Cancha Norte'),
]);

void main() {
  testWidgets('focuses the field and offers zones of the catalog', (
    tester,
  ) async {
    await _pumpZoneSearch(tester, catalog: _quitoCatalog());
    await tester.pump();

    expect(tester.widget<TextField>(_field).focusNode!.hasFocus, isTrue);
    expect(find.text(ComplexSearchText.zoneFieldHelp), findsOneWidget);

    await _type(tester, 'iñaq');

    expect(find.text('Iñaquito, Quito'), findsOneWidget);
  });

  testWidgets('does not ask for suggestions below 2 characters', (
    tester,
  ) async {
    final catalog = _quitoCatalog();
    await _pumpZoneSearch(tester, catalog: catalog);

    await _type(tester, 'q');

    expect(catalog.callCount, 0);
  });

  testWidgets('picking a zone lists its complexes without distance', (
    tester,
  ) async {
    final handle = tester.ensureSemantics();
    final selected = await _pumpZoneSearch(tester, catalog: _quitoCatalog());

    await _type(tester, 'inaq');
    await tester.tap(find.text('Iñaquito, Quito'));
    await tester.pumpAndSettle();

    expect(find.text(zoneResultsTitle('Iñaquito, Quito')), findsOneWidget);
    expect(find.byType(AppComplexCard), findsNWidgets(2));
    expect(
      tester
          .widgetList<AppComplexCard>(find.byType(AppComplexCard))
          .every((card) => card.distanceText == null),
      isTrue,
    );
    expect(find.textContaining(' km'), findsNothing);

    await tester.tap(find.byType(AppComplexCard).first);
    expect(selected.single.name, 'Canchas El Sol');
    handle.dispose();
  });

  testWidgets('without matches says so and searches nothing', (tester) async {
    final catalog = _quitoCatalog();
    await _pumpZoneSearch(tester, catalog: catalog);

    await _type(tester, 'xyz');
    await tester.testTextInput.receiveAction(TextInputAction.search);
    await tester.pumpAndSettle();

    expect(find.text(ComplexSearchText.noSuggestions), findsOneWidget);
    expect(find.byType(AppComplexCard), findsNothing);
    expect(catalog.callCount, 1);
  });

  testWidgets('failed suggestions do not block the field', (tester) async {
    final catalog = _quitoCatalog()..isOffline = true;
    await _pumpZoneSearch(tester, catalog: catalog);

    await _type(tester, 'quito');
    expect(find.text(ComplexSearchText.suggestionsFailed), findsOneWidget);

    catalog.isOffline = false;
    await _type(tester, 'quito ');
    expect(find.text('Iñaquito, Quito'), findsOneWidget);
  });

  testWidgets('the search key picks the first suggestion', (tester) async {
    await _pumpZoneSearch(tester, catalog: _quitoCatalog());

    await _type(tester, 'ponce');
    await tester.testTextInput.receiveAction(TextInputAction.search);
    await tester.pumpAndSettle();

    expect(find.text(zoneResultsTitle('Ponceano, Quito')), findsOneWidget);
  });

  testWidgets('arrows move the active suggestion and Escape closes', (
    tester,
  ) async {
    await _pumpZoneSearch(tester, catalog: _quitoCatalog());

    await _type(tester, 'quito');
    await tester.sendKeyEvent(LogicalKeyboardKey.arrowDown);
    await tester.sendKeyEvent(LogicalKeyboardKey.arrowDown);
    await tester.pump();
    await tester.testTextInput.receiveAction(TextInputAction.search);
    await tester.pumpAndSettle();
    expect(find.text(zoneResultsTitle('Ponceano, Quito')), findsOneWidget);

    await _type(tester, 'quit');
    expect(find.text('Iñaquito, Quito'), findsOneWidget);
    await tester.sendKeyEvent(LogicalKeyboardKey.escape);
    await tester.pump();
    expect(find.text('Iñaquito, Quito'), findsNothing);
  });

  testWidgets('a late suggestion answer is ignored', (tester) async {
    final slow = _ScriptedSuggestions();
    await _pumpZoneSearch(
      tester,
      catalog: _quitoCatalog(),
      suggestionsApi: slow,
    );

    await _type(tester, 'qu');
    await _type(tester, 'pon');
    slow.answer('pon', 'Ponceano, Quito');
    await tester.pump();
    slow.answer('qu', 'Iñaquito, Quito');
    await tester.pump();

    expect(find.text('Ponceano, Quito'), findsOneWidget);
    expect(find.text('Iñaquito, Quito'), findsNothing);
  });

  testWidgets('empty zone offers to change the zone', (tester) async {
    final catalog = catalogOf(
      [complexAt('only', 1, zone: inaquito)],
      zones: const [inaquito, ponceano],
    );
    await _pumpZoneSearch(
      tester,
      catalog: catalog,
      suggestionsApi: _ScriptedSuggestions(immediate: 'Ponceano, Quito'),
    );

    await _type(tester, 'ponce');
    await tester.tap(find.text('Ponceano, Quito'));
    await tester.pumpAndSettle();
    expect(find.text(zoneEmpty('Ponceano, Quito')), findsOneWidget);

    await tester.tap(find.text(ComplexSearchText.changeZone));
    await tester.pump();
    final field = tester.widget<TextField>(_field);
    expect(field.focusNode!.hasFocus, isTrue);
    expect(field.controller!.selection.extentOffset, 'Ponceano, Quito'.length);
    expect(field.controller!.selection.baseOffset, 0);
  });

  testWidgets('a failed zone search keeps the text and retries', (
    tester,
  ) async {
    final catalog = _quitoCatalog();
    await _pumpZoneSearch(tester, catalog: catalog);

    await _type(tester, 'inaq');
    catalog.isOffline = true;
    await tester.tap(find.text('Iñaquito, Quito'));
    await tester.pumpAndSettle();
    expect(find.text(ComplexSearchText.zoneFailed), findsOneWidget);

    catalog.isOffline = false;
    await tester.tap(find.text(ComplexSearchText.retry));
    await tester.pumpAndSettle();
    expect(find.byType(AppComplexCard), findsNWidgets(2));
    expect(
      tester.widget<TextField>(_field).controller!.text,
      'Iñaquito, Quito',
    );
  });

  testWidgets('a zone no longer active asks for another one', (tester) async {
    await _pumpZoneSearch(
      tester,
      catalog: catalogOf([]),
      suggestionsApi: _ScriptedSuggestions(immediate: 'Retirada, Quito'),
    );

    await _type(tester, 'reti');
    await tester.tap(find.text('Retirada, Quito'));
    await tester.pumpAndSettle();

    expect(find.text(ComplexSearchText.zoneNotFound), findsOneWidget);
  });

  testWidgets('«✕» clears the text and the results', (tester) async {
    await _pumpZoneSearch(tester, catalog: _quitoCatalog());
    await _type(tester, 'inaq');
    await tester.tap(find.text('Iñaquito, Quito'));
    await tester.pumpAndSettle();

    await tester.tap(find.byTooltip(ComplexSearchText.clearText));
    await tester.pump();

    expect(tester.widget<TextField>(_field).controller!.text, isEmpty);
    expect(find.byType(AppComplexCard), findsNothing);
  });

  testWidgets('with the permission blocked, points to the settings', (
    tester,
  ) async {
    final location = FakePlayerLocation(
      status: LocationPermissionStatus.blocked,
    );
    await _pumpZoneSearch(tester, catalog: _quitoCatalog(), location: location);

    await tester.tap(find.text(ComplexSearchText.useMyLocation));
    await tester.pump();

    expect(find.text(ComplexSearchText.permissionBlocked), findsOneWidget);
    await tester.tap(find.text(ComplexSearchText.openSettings));
    expect(location.appSettingsOpened, 1);
  });
}

/// Suggestions answered when the test says, one label per text.
class _ScriptedSuggestions implements ZoneSuggestionsApi {
  _ScriptedSuggestions({this.immediate});

  /// When set, every text is answered at once with this label.
  final String? immediate;
  final Map<String, Completer<List<ZoneSuggestion>>> _pending = {};

  static ZoneSuggestion _suggestion(String label) => ZoneSuggestion(
    zoneId: 'zone-${label.split(',').first.toLowerCase()}',
    cityId: 'city-quito',
    label: label,
  );

  @override
  Future<List<ZoneSuggestion>> suggestZones(String text) {
    final label = immediate;
    if (label != null) return Future.value([_suggestion(label)]);
    return (_pending[text] = Completer()).future;
  }

  void answer(String text, String label) =>
      _pending.remove(text)!.complete([_suggestion(label)]);
}
