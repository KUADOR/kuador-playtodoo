import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:playtodoo/shared/ui/app_complex_card.dart';

import '../../support/themed.dart';

const String _label =
    r'Canchas El Sol, Av. Amazonas, precios de $25,00 a $40,00 por hora, a 1,2 km';

Widget _card({VoidCallback? onTap, String? distanceText = 'a 1,2 km'}) =>
    SingleChildScrollView(
      child: AppComplexCard(
        name: 'Canchas El Sol',
        address: 'Av. Amazonas',
        priceText: r'$25,00 – $40,00 / hora',
        distanceText: distanceText,
        photoUrl: 'https://example.test/cover.jpg',
        semanticLabel: _label,
        onTap: onTap ?? () {},
      ),
    );

void main() {
  testWidgets('the whole card is one button with one label', (tester) async {
    final handle = tester.ensureSemantics();
    var taps = 0;
    await pumpThemed(tester, _card(onTap: () => taps++));

    final card = find.bySemanticsLabel(_label);
    expect(card, findsOneWidget);
    expect(tester.getSemantics(card).flagsCollection.isButton, isTrue);
    expect(find.bySemanticsLabel('Canchas El Sol'), findsNothing);

    await tester.tap(find.byType(AppComplexCard));
    expect(taps, 1);
    handle.dispose();
  });

  testWidgets('a photo that fails shows a placeholder and keeps the data', (
    tester,
  ) async {
    await pumpThemed(tester, _card());
    await tester.pumpAndSettle();

    expect(find.byKey(const ValueKey('photo-placeholder')), findsOneWidget);
    expect(find.text('Canchas El Sol'), findsOneWidget);
    expect(find.text(r'$25,00 – $40,00 / hora'), findsOneWidget);
  });

  testWidgets('the distance is optional', (tester) async {
    await pumpThemed(tester, _card(distanceText: null));

    expect(find.text('a 1,2 km'), findsNothing);
  });

  testWidgets('with text at 200 % nothing overflows', (tester) async {
    tester.view
      ..devicePixelRatio = 1
      ..physicalSize = const Size(390, 844);
    addTearDown(tester.view.reset);
    await pumpThemed(
      tester,
      MediaQuery(
        data: const MediaQueryData(textScaler: TextScaler.linear(2)),
        child: _card(),
      ),
    );

    expect(tester.takeException(), isNull);
  });

  testWidgets('the skeleton is announced only with a label', (tester) async {
    final handle = tester.ensureSemantics();
    await pumpThemed(
      tester,
      const SingleChildScrollView(
        child: Column(
          children: [
            AppComplexCardSkeleton(label: 'Buscando complejos cercanos'),
            AppComplexCardSkeleton(),
          ],
        ),
      ),
    );

    expect(
      find.bySemanticsLabel('Buscando complejos cercanos'),
      findsOneWidget,
    );
    handle.dispose();
  });
}
