import 'package:material_ui/material_ui.dart';

import '../../core/design/tokens.g.dart';
import '../../shared/ui/app_button.dart';
import '../booking/data/in_memory_bookings_api.dart';
import '../booking/domain/bookable_court.dart';
import '../booking/domain/player_booking.dart';
import '../player_account/data/in_memory_player_session.dart';
import '../player_account/presentation/account_access.dart';
import '../player_account/presentation/account_pending_screen.dart';
import '../tenant/data/in_memory_tenant_api.dart';
import '../tenant/domain/tenant_api.dart';
import 'complex_detail_flow.dart';
import 'data/in_memory_public_complex_api.dart';
import 'data/sample_public_complexes.dart';
import 'domain/public_complex.dart';

/// Debug-only entry to try M3, M4 and M5 against the contract mock, until
/// the search (PLATODO-145) opens the complex and the app talks to the real
/// `api` (PLATODO-149). Every value is sample data.
class ComplexDetailPreviewScreen extends StatefulWidget {
  const ComplexDetailPreviewScreen({super.key});

  static const String title = 'Detalle del complejo';
  static const String signedIn = 'Sesión de prueba iniciada.';
  static const String signedOut =
      'Sin sesión: ves los horarios y reservar '
      'te pide una cuenta.';
  static const String signOut = 'Cerrar la sesión de prueba';

  @override
  State<ComplexDetailPreviewScreen> createState() =>
      _ComplexDetailPreviewScreenState();
}

/// One way to open a sample complex.
typedef _Scenario = ({
  String label,
  String subdomain,
  TenantAccess access,
  bool isOffline,
});

class _ComplexDetailPreviewScreenState
    extends State<ComplexDetailPreviewScreen> {
  static const Duration _latency = Duration(milliseconds: 600);
  static const ActiveTenant _active = ActiveTenant(displayName: 'Complejo');

  /// Local hours taken by other players on every day of the preview.
  static const List<int> _takenHours = [18, 21];
  static const CourtHours _hours = SamplePublicComplexes.hours;

  static const List<_Scenario> _scenarios = [
    (
      label: 'Canchas El Sol',
      subdomain: SamplePublicComplexes.canchasElSol,
      access: _active,
      isOffline: false,
    ),
    (
      label: 'Complejo con un día lleno',
      subdomain: SamplePublicComplexes.laEsquina,
      access: _active,
      isOffline: false,
    ),
    (
      label: 'Complejo sin canchas',
      subdomain: SamplePublicComplexes.withoutCourts,
      access: _active,
      isOffline: false,
    ),
    (
      label: 'Complejo no disponible',
      subdomain: SamplePublicComplexes.canchasElSol,
      access: UnavailableTenant(),
      isOffline: false,
    ),
    (
      label: 'Sin conexión al cargar el complejo',
      subdomain: SamplePublicComplexes.canchasElSol,
      access: _active,
      isOffline: true,
    ),
  ];

  final InMemoryPlayerSession _session = InMemoryPlayerSession();

  late final AccountAccess _accountAccess = AccountAccess(
    session: _session,
    openAccount: _openAccount,
  );

  static DateTime _now() => DateTime.now().toUtc();

  Future<void> _openAccount(BuildContext context, AccountAction action) {
    return Navigator.of(context, rootNavigator: true).push(
      MaterialPageRoute<void>(
        builder: (_) => AccountPendingScreen(
          action: action,
          onUseSampleAccount: () => setState(() => _session.isSignedIn = true),
        ),
      ),
    );
  }

  void _open(_Scenario scenario) {
    openComplexDetail(
      context,
      subdomain: scenario.subdomain,
      apisFor: (subdomain) => _apisFor(subdomain, scenario),
      accountAccess: _accountAccess,
      now: _now,
    );
  }

  ComplexApis _apisFor(String subdomain, _Scenario scenario) {
    final complex = SamplePublicComplexes.bySubdomain[subdomain]!;
    final bookings = InMemoryBookingsApi(
      courtDurations: {
        for (final court in complex.courts)
          court.id: Duration(minutes: CourtAvailability.defaultSlotMinutes),
      },
      now: _now,
      latency: _latency,
      occupiedByOthers: _occupiedByOthers(subdomain, complex),
    );
    final publicApi = InMemoryPublicComplexApi(
      complex: complex,
      courtHours: SamplePublicComplexes.hoursOf(complex),
      utcOffset: SamplePublicComplexes.utcOffset,
      now: _now,
      occupancy: (courtId, from, to) =>
          bookings.getCourtOccupancy(courtId: courtId, from: from, to: to),
      latency: _latency,
    )..isOffline = scenario.isOffline;
    return ComplexApis(
      tenant: InMemoryTenantApi(access: scenario.access, latency: _latency),
      publicComplex: publicApi,
      bookings: bookings,
    );
  }

  /// Canchas El Sol has [_takenHours] taken today; the court of La Esquina
  /// is taken the whole day, to see «No quedan horarios libres este día».
  Map<String, List<OccupiedRange>> _occupiedByOthers(
    String subdomain,
    PublicComplex complex,
  ) {
    const timeZone = ComplexTimeZone(
      utcOffset: SamplePublicComplexes.utcOffset,
    );
    final local = timeZone.toLocal(_now());
    final today =
        '${local.year}-${local.month.toString().padLeft(2, '0')}-'
        '${local.day.toString().padLeft(2, '0')}';
    OccupiedRange range(Duration from, Duration to) => OccupiedRange(
      start: timeZone.toUtc(today, from),
      end: timeZone.toUtc(today, to),
    );
    final isFullDay = subdomain == SamplePublicComplexes.laEsquina;
    return {
      for (final court in complex.courts)
        court.id: isFullDay
            ? [range(_hours.opensAt, _hours.closesAt)]
            : [
                for (final hour in _takenHours)
                  range(Duration(hours: hour), Duration(hours: hour + 1)),
              ],
    };
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text(ComplexDetailPreviewScreen.title)),
      body: SafeArea(
        child: ListView(
          padding: const EdgeInsets.all(AppTokens.space4),
          children: [
            Text(
              _session.isSignedIn
                  ? ComplexDetailPreviewScreen.signedIn
                  : ComplexDetailPreviewScreen.signedOut,
            ),
            if (_session.isSignedIn) ...[
              const SizedBox(height: AppTokens.space3),
              AppButton(
                label: ComplexDetailPreviewScreen.signOut,
                variant: AppButtonVariant.text,
                onPressed: () => setState(() => _session.isSignedIn = false),
              ),
            ],
            for (final scenario in _scenarios) ...[
              const SizedBox(height: AppTokens.space3),
              AppButton(
                label: scenario.label,
                variant: AppButtonVariant.secondary,
                onPressed: () => _open(scenario),
              ),
            ],
          ],
        ),
      ),
    );
  }
}
