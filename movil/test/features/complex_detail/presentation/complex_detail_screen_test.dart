import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:playtodoo/features/complex_detail/domain/public_complex.dart';
import 'package:playtodoo/features/complex_detail/presentation/complex_detail_screen.dart';
import 'package:playtodoo/features/complex_detail/presentation/complex_detail_text.dart';

import '../../booking/booking_test_support.dart' show FakeClock, pumpPhoneApp;
import '../complex_detail_test_support.dart';

const Duration _latency = Duration(milliseconds: 500);

/// What the screen asked its owner to do.
class _Calls {
  int back = 0;
  int findAnother = 0;
  int loadFailed = 0;
  final List<PublicCourt> courts = [];
}

Future<_Calls> _pump(WidgetTester tester, TestComplex complex) async {
  final calls = _Calls();
  await pumpPhoneApp(
    tester,
    ComplexDetailScreen(
      api: complex.publicComplex,
      onBack: () => calls.back++,
      onFindAnotherComplex: () => calls.findAnother++,
      onLoadFailed: () => calls.loadFailed++,
      onCourtSelected: (_, _, court) => calls.courts.add(court),
    ),
  );
  return calls;
}

void main() {
  late FakeClock clock;

  setUp(() => clock = detailClock());

  testWidgets('while loading, a skeleton is announced', (tester) async {
    final complex = TestComplex(complexA, clock, latency: _latency);
    await _pump(tester, complex);

    expect(find.bySemanticsLabel(ComplexDetailText.loading), findsOneWidget);
    await tester.pump(_latency);
    expect(find.text(complexA.name), findsOneWidget);
  });

  testWidgets('without a session it shows photos, name, address, the price '
      'range and every court with its price per hour', (tester) async {
    final complex = TestComplex(complexA, clock);
    await _pump(tester, complex);
    await tester.pump();

    expect(find.text('Canchas El Sol'), findsOneWidget);
    expect(find.text('Av. Amazonas N34-120 y Av. Atahualpa'), findsOneWidget);
    expect(find.text('Iñaquito, Quito'), findsOneWidget);
    expect(find.text(r'$25,00 – $40,00 / hora'), findsOneWidget);
    expect(find.text('Cancha 1'), findsOneWidget);
    expect(find.text(r'$25,00 / hora'), findsOneWidget);
    expect(find.text('Cancha 2 (sintética)'), findsOneWidget);
    expect(find.text(r'$40,00 / hora'), findsOneWidget);
    expect(find.text(ComplexDetailText.seeSlots), findsNWidgets(2));
    expect(
      find.bySemanticsLabel(r'Cancha 1, $25,00 por hora, Ver horarios'),
      findsOneWidget,
    );
  });

  testWidgets('tapping a court opens its slots', (tester) async {
    final complex = TestComplex(complexA, clock);
    final calls = await _pump(tester, complex);
    await tester.pump();

    await tester.tap(find.text('Cancha 2 (sintética)'));
    expect(calls.courts, [courtTwo]);
  });

  testWidgets('the gallery moves with its buttons and announces each photo', (
    tester,
  ) async {
    final complex = TestComplex(complexA, clock);
    await _pump(tester, complex);
    await tester.pump();

    expect(find.text('1/3'), findsOneWidget);
    expect(
      find.bySemanticsLabel('Foto 1 de 3 de Canchas El Sol'),
      findsOneWidget,
    );

    await tester.tap(find.bySemanticsLabel(ComplexDetailText.nextPhoto));
    await tester.pumpAndSettle();
    expect(find.text('2/3'), findsOneWidget);

    await tester.tap(find.bySemanticsLabel(ComplexDetailText.previousPhoto));
    await tester.pumpAndSettle();
    expect(find.text('1/3'), findsOneWidget);
  });

  testWidgets('with a single photo there are no controls nor counter', (
    tester,
  ) async {
    final complex = TestComplex(complexB, clock);
    await _pump(tester, complex);
    await tester.pump();

    expect(find.text('1/1'), findsNothing);
    expect(find.bySemanticsLabel(ComplexDetailText.nextPhoto), findsNothing);
  });

  testWidgets('a complex without courts says so and offers another one', (
    tester,
  ) async {
    const empty = PublicComplex(
      name: 'Complejo sin canchas',
      address: 'Dirección de prueba',
      zoneName: null,
      cityName: null,
      photos: [ComplexPhoto(id: 'p', url: 'https://c.test/p')],
      courts: [],
    );
    final complex = TestComplex(empty, clock);
    final calls = await _pump(tester, complex);
    await tester.pump();

    expect(find.text(ComplexDetailText.noCourts), findsOneWidget);
    expect(find.text('Precio no disponible'), findsOneWidget);
    await tester.tap(find.text(ComplexDetailText.findAnotherComplex));
    expect(calls.findAnother, 1);
  });

  testWidgets('a load error offers Reintentar, which loads again', (
    tester,
  ) async {
    final complex = TestComplex(complexA, clock);
    complex.publicComplex.isOffline = true;
    final calls = await _pump(tester, complex);
    await tester.pump();

    expect(find.text(ComplexDetailText.loadFailed), findsOneWidget);
    expect(calls.loadFailed, 1);

    complex.publicComplex.isOffline = false;
    await tester.tap(find.text(ComplexDetailText.retry));
    await tester.pump();
    expect(find.text(complexA.name), findsOneWidget);
  });

  testWidgets('the back button leaves the complex', (tester) async {
    final complex = TestComplex(complexA, clock);
    final calls = await _pump(tester, complex);
    await tester.pump();

    await tester.tap(find.byType(BackButton));
    expect(calls.back, 1);
  });

  testWidgets('meets the tap target, label and contrast guidelines', (
    tester,
  ) async {
    final handle = tester.ensureSemantics();
    final complex = TestComplex(complexA, clock);
    await _pump(tester, complex);
    await tester.pump();

    await expectLater(tester, meetsGuideline(androidTapTargetGuideline));
    await expectLater(tester, meetsGuideline(iOSTapTargetGuideline));
    await expectLater(tester, meetsGuideline(labeledTapTargetGuideline));
    await expectLater(tester, meetsGuideline(textContrastGuideline));
    handle.dispose();
  });
}
