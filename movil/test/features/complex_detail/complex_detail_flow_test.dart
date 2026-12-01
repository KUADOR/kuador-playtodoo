import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:playtodoo/features/booking/domain/player_booking.dart';
import 'package:playtodoo/features/booking/presentation/booking_text.dart';
import 'package:playtodoo/features/booking/presentation/court_booking_screen.dart';
import 'package:playtodoo/features/booking/presentation/pending_booking_screen.dart';
import 'package:playtodoo/features/complex_detail/complex_detail_flow.dart';
import 'package:playtodoo/features/complex_detail/domain/public_complex_api.dart';
import 'package:playtodoo/features/complex_detail/presentation/complex_detail_screen.dart';
import 'package:playtodoo/features/player_account/data/in_memory_player_session.dart';
import 'package:playtodoo/features/player_account/presentation/account_access.dart';
import 'package:playtodoo/features/player_account/presentation/account_text.dart';
import 'package:playtodoo/features/tenant/domain/tenant_api.dart';
import 'package:playtodoo/features/tenant/presentation/tenant_text.dart';
import 'package:playtodoo/shared/ui/booking_calendar/calendar_slot_tile.dart';
import 'package:playtodoo/shared/ui/booking_calendar/calendar_types.dart';

import '../booking/booking_test_support.dart'
    show FakeClock, pumpPhoneApp, sendAppToBackgroundAndBack;
import 'complex_detail_test_support.dart';

const String _searchTitle = 'Búsqueda';
const String _openA = 'Abrir A';
const String _openB = 'Abrir B';
const String _subdomainA = 'canchas-el-sol';
const String _subdomainB = 'complejo-la-esquina';

Finder _slot(String start) => find.byWidgetPredicate(
  (widget) => widget is CalendarSlotTile && widget.slot.start == start,
);

SlotStatus _slotStatus(WidgetTester tester, String start) =>
    tester.widget<CalendarSlotTile>(_slot(start)).slot.status;

Finder get _reserveButton =>
    find.widgetWithText(FilledButton, BookingText.reserve);

/// The search stand-in: it opens complex A or B through [openComplexDetail],
/// as the cards of M1 and M2 do.
class _Harness {
  _Harness(this.clock, {required this.complexes});

  final FakeClock clock;
  final Map<String, TestComplex> complexes;
  final InMemoryPlayerSession session = InMemoryPlayerSession();
  final List<AccountAction> accountActions = [];

  /// What the player does on the account screens.
  void Function() onAccountScreen = () {};

  late final AccountAccess accountAccess = AccountAccess(
    session: session,
    openAccount: (_, action) async {
      accountActions.add(action);
      onAccountScreen();
    },
  );

  Future<void> pump(WidgetTester tester) async {
    await pumpPhoneApp(
      tester,
      Builder(
        builder: (context) => Scaffold(
          body: Column(
            children: [
              const Text(_searchTitle),
              for (final (label, subdomain) in [
                (_openA, _subdomainA),
                (_openB, _subdomainB),
              ])
                TextButton(
                  onPressed: () => openComplexDetail(
                    context,
                    subdomain: subdomain,
                    apisFor: (subdomain) => complexes[subdomain]!.apis,
                    accountAccess: accountAccess,
                    now: clock.call,
                  ),
                  child: Text(label),
                ),
            ],
          ),
        ),
      ),
    );
  }
}

Future<void> _openCourtOne(WidgetTester tester) async {
  await tester.tap(find.text(_openA));
  await tester.pumpAndSettle();
  await tester.tap(find.text(courtOne.name));
  await tester.pumpAndSettle();
}

void main() {
  late FakeClock clock;
  late TestComplex complexOfA;
  late _Harness harness;

  setUp(() {
    clock = detailClock();
    complexOfA = TestComplex(
      complexA,
      clock,
      occupiedByOthers: {
        courtOne.id: [
          OccupiedRange(start: complexHour(18), end: complexHour(19)),
        ],
      },
    );
    harness = _Harness(
      clock,
      complexes: {
        _subdomainA: complexOfA,
        _subdomainB: TestComplex(complexB, clock),
      },
    );
  });

  testWidgets('criterion 12: without a session the player sees the courts '
      'and the free 60-minute slots of the complex', (tester) async {
    await harness.pump(tester);
    await _openCourtOne(tester);

    expect(find.byType(CourtBookingScreen), findsOneWidget);
    expect(find.text(courtOne.name), findsOneWidget);
    expect(find.text(complexA.name), findsOneWidget);
    expect(_slotStatus(tester, '19:00'), SlotStatus.available);
    expect(find.bySemanticsLabel('19:00 a 20:00, Libre'), findsOneWidget);
    expect(harness.accountActions, isEmpty);
    expect(complexOfA.publicComplex.requestedCourtIds, [courtOne.id]);
  });

  testWidgets('criterion 14: a booked or blocked slot shows as Ocupado and '
      'cannot be selected', (tester) async {
    await harness.pump(tester);
    await _openCourtOne(tester);

    expect(_slotStatus(tester, '18:00'), SlotStatus.occupied);
    expect(find.bySemanticsLabel('18:00 a 19:00, Ocupado'), findsOneWidget);

    await tester.tap(_slot('18:00'));
    await tester.pump();
    expect(find.text(BookingText.chooseFreeSlot), findsOneWidget);
    expect(tester.widget<FilledButton>(_reserveButton).onPressed, isNull);
  });

  group('criterion 13: «Reservar cancha» without a session', () {
    testWidgets('asks for an account and books nothing; «Ahora no» keeps '
        'the selection', (tester) async {
      await harness.pump(tester);
      await _openCourtOne(tester);
      await tester.tap(_slot('20:00'));
      await tester.pump();

      await tester.tap(_reserveButton);
      await tester.pumpAndSettle();

      expect(find.text(AccountText.accountRequiredTitle), findsOneWidget);
      expect(
        find.text('Cancha 1 · viernes 4 de diciembre de 2026 · 20:00–21:00'),
        findsNWidgets(2),
        reason: 'in the sheet and in the footer',
      );
      expect(find.text(AccountText.slotNotHeld), findsOneWidget);
      expect(find.text(AccountText.signIn), findsOneWidget);
      expect(find.text(AccountText.createAccount), findsOneWidget);
      expect(await complexOfA.occupiedToday(courtOne.id), hasLength(1));

      await tester.tap(find.text(AccountText.notNow));
      await tester.pumpAndSettle();

      expect(find.text(AccountText.accountRequiredTitle), findsNothing);
      expect(_slotStatus(tester, '20:00'), SlotStatus.selected);
      expect(find.byType(PendingBookingScreen), findsNothing);
      expect(harness.accountActions, isEmpty);
      expect(await complexOfA.occupiedToday(courtOne.id), hasLength(1));
    });

    testWidgets('both buttons go to the single account entry; back signed '
        'in, the selection is kept and booking needs a new tap', (
      tester,
    ) async {
      harness.onAccountScreen = () => harness.session.isSignedIn = true;
      await harness.pump(tester);
      await _openCourtOne(tester);
      await tester.tap(_slot('20:00'));
      await tester.pump();

      await tester.tap(_reserveButton);
      await tester.pumpAndSettle();
      await tester.tap(find.text(AccountText.createAccount));
      await tester.pumpAndSettle();

      expect(harness.accountActions, [AccountAction.createAccount]);
      expect(_slotStatus(tester, '20:00'), SlotStatus.selected);
      expect(find.byType(PendingBookingScreen), findsNothing);
      expect(await complexOfA.occupiedToday(courtOne.id), hasLength(1));

      await tester.tap(_reserveButton);
      await tester.pumpAndSettle();
      expect(find.byType(PendingBookingScreen), findsOneWidget);
      expect(await complexOfA.occupiedToday(courtOne.id), hasLength(2));
      await tester.pumpWidget(const SizedBox.shrink());
    });

    testWidgets('if the slot was taken meanwhile, the selection is cleared '
        'with a notice', (tester) async {
      harness.onAccountScreen = () => complexOfA.bookings.occupyByOthers(
        courtOne.id,
        OccupiedRange(start: complexHour(20), end: complexHour(21)),
      );
      await harness.pump(tester);
      await _openCourtOne(tester);
      await tester.tap(_slot('20:00'));
      await tester.pump();

      await tester.tap(_reserveButton);
      await tester.pumpAndSettle();
      await tester.tap(find.text(AccountText.signIn));
      await tester.pumpAndSettle();

      expect(harness.accountActions, [AccountAction.signIn]);
      expect(find.text(BookingText.slotTakenOnRefresh), findsOneWidget);
      expect(_slotStatus(tester, '20:00'), SlotStatus.occupied);
      expect(find.text(BookingText.chooseFreeSlot), findsOneWidget);
    });
  });

  testWidgets('signed in, a conflict shows the notice and the slots are '
      'loaded again', (tester) async {
    harness.session.isSignedIn = true;
    await harness.pump(tester);
    await _openCourtOne(tester);
    await tester.tap(_slot('21:00'));
    await tester.pump();
    complexOfA.bookings.occupyByOthers(
      courtOne.id,
      OccupiedRange(start: complexHour(21), end: complexHour(22)),
    );

    await tester.tap(_reserveButton);
    await tester.pumpAndSettle();

    expect(find.text(BookingText.slotUnavailable), findsOneWidget);
    await tester.tap(find.text(BookingText.chooseAnotherSlot));
    await tester.pumpAndSettle();
    expect(_slotStatus(tester, '21:00'), SlotStatus.occupied);
  });

  testWidgets('coming back to the foreground loads the slots again', (
    tester,
  ) async {
    await harness.pump(tester);
    await _openCourtOne(tester);
    expect(_slotStatus(tester, '22:00'), SlotStatus.available);

    complexOfA.bookings.occupyByOthers(
      courtOne.id,
      OccupiedRange(start: complexHour(22), end: complexHour(23)),
    );
    sendAppToBackgroundAndBack(tester);
    await tester.pumpAndSettle();

    expect(_slotStatus(tester, '22:00'), SlotStatus.occupied);
  });

  testWidgets('a day with every slot taken offers the next day', (
    tester,
  ) async {
    complexOfA.bookings.occupyByOthers(
      courtOne.id,
      OccupiedRange(start: complexHour(19), end: complexHour(23)),
    );
    await harness.pump(tester);
    await _openCourtOne(tester);

    expect(find.text(BookingText.noFreeSlotsLeft), findsOneWidget);

    await tester.tap(find.text(BookingText.seeNextDay));
    await tester.pumpAndSettle();

    expect(find.text(BookingText.noFreeSlotsLeft), findsNothing);
    expect(find.text('sábado 5 de diciembre de 2026'), findsOneWidget);
    expect(_slotStatus(tester, '18:00'), SlotStatus.available);
  });

  testWidgets('opening another complex discards the previous one: its '
      'courts are never shown, even when its answer arrives late', (
    tester,
  ) async {
    const latency = Duration(seconds: 2);
    final slowA = TestComplex(complexA, clock, latency: latency);
    final complexOfB = TestComplex(complexB, clock);
    harness = _Harness(
      clock,
      complexes: {_subdomainA: slowA, _subdomainB: complexOfB},
    );
    await harness.pump(tester);

    await tester.tap(find.text(_openA));
    await tester.pump();
    await tester.pump(const Duration(milliseconds: 500));
    // The system back, while A is still loading.
    await tester.binding.handlePopRoute();
    await tester.pumpAndSettle();
    expect(find.text(_searchTitle), findsOneWidget);

    await tester.tap(find.text(_openB));
    await tester.pumpAndSettle();
    await tester.pump(latency);
    await tester.pumpAndSettle();

    expect(find.text(complexB.name), findsOneWidget);
    expect(find.text(complexA.name), findsNothing);
    expect(find.text(courtOne.name), findsNothing);

    await tester.tap(find.text(courtOfB.name));
    await tester.pumpAndSettle();
    expect(complexOfB.publicComplex.requestedCourtIds, [courtOfB.id]);
    expect(slowA.publicComplex.requestedCourtIds, isEmpty);
  });

  testWidgets('a complex that is not available shows the existing state '
      'screen; «Ir a Playtodoo» goes back to the search', (tester) async {
    harness = _Harness(
      clock,
      complexes: {
        _subdomainA: TestComplex(
          complexA,
          clock,
          access: const UnavailableTenant(),
        ),
      },
    );
    await harness.pump(tester);
    await tester.tap(find.text(_openA));
    await tester.pumpAndSettle();

    expect(find.text(TenantText.unavailableTitle), findsOneWidget);
    expect(find.byType(ComplexDetailScreen), findsNothing);

    await tester.tap(find.text(TenantText.goToPlatform));
    await tester.pumpAndSettle();
    expect(find.text(_searchTitle), findsOneWidget);
  });

  testWidgets('when the detail fails because the complex was suspended '
      'meanwhile, the gate checks it again and leaves it', (tester) async {
    const latency = Duration(milliseconds: 500);
    final suspended = TestComplex(complexA, clock, latency: latency);
    harness = _Harness(clock, complexes: {_subdomainA: suspended});
    await harness.pump(tester);

    await tester.tap(find.text(_openA));
    await tester.pump();
    await tester.pump(latency);
    expect(find.byType(ComplexDetailScreen), findsOneWidget);

    suspended.tenant.access = const UnavailableTenant();
    suspended.publicComplex.problem =
        PublicComplexProblemCode.tenantUnavailable;
    await tester.pump(latency);
    await tester.pump(latency);
    await tester.pumpAndSettle();

    expect(find.text(TenantText.unavailableTitle), findsOneWidget);
    expect(find.byType(ComplexDetailScreen), findsNothing);
  });
}
