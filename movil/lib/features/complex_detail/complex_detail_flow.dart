import 'package:material_ui/material_ui.dart';

import '../../shared/ui/booking_calendar/calendar_types.dart';
import '../booking/domain/bookings_api.dart';
import '../booking/presentation/court_booking_screen.dart';
import '../player_account/presentation/account_access.dart';
import '../tenant/domain/tenant_api.dart';
import '../tenant/presentation/tenant_gate.dart';
import 'domain/public_complex.dart';
import 'domain/public_complex_api.dart';
import 'presentation/complex_detail_screen.dart';
import 'presentation/public_court_schedule.dart';

/// The apis of one complex, all bound to its subdomain. A new set is created
/// each time a complex is opened, so nothing loaded for the previous complex
/// is ever shown for the next one.
@immutable
class ComplexApis {
  const ComplexApis({
    required this.tenant,
    required this.publicComplex,
    required this.bookings,
  });

  final TenantApi tenant;
  final PublicComplexApi publicComplex;
  final BookingsApi bookings;
}

/// Opens the complex on [subdomain] above the current screen: its state is
/// checked first (`TenantGate`), then the detail (M3) leads to the slots of
/// a court (M4). Leaving it, or «Ir a Playtodoo», goes back to the screen
/// that opened it, with its list and position.
Future<void> openComplexDetail(
  BuildContext context, {
  required String subdomain,
  required ComplexApis Function(String subdomain) apisFor,
  required AccountAccess accountAccess,
  required DateTime Function() now,
}) {
  final navigator = Navigator.of(context);
  return navigator.push(
    MaterialPageRoute<void>(
      builder: (_) => ComplexDetailFlow(
        key: ValueKey(subdomain),
        apis: apisFor(subdomain),
        accountAccess: accountAccess,
        now: now,
        onLeave: navigator.pop,
      ),
    ),
  );
}

/// The screens of one complex behind its `TenantGate`.
class ComplexDetailFlow extends StatelessWidget {
  const ComplexDetailFlow({
    super.key,
    required this.apis,
    required this.accountAccess,
    required this.now,
    required this.onLeave,
  });

  final ComplexApis apis;
  final AccountAccess accountAccess;

  /// Device clock.
  final DateTime Function() now;
  final VoidCallback onLeave;

  @override
  Widget build(BuildContext context) {
    return TenantGate(
      api: apis.tenant,
      onGoToPlatform: onLeave,
      complexBuilder: (gateContext) => ComplexDetailScreen(
        api: apis.publicComplex,
        onBack: onLeave,
        onFindAnotherComplex: onLeave,
        onLoadFailed: () => TenantGate.recheck(gateContext),
        onCourtSelected: _openCourt,
      ),
    );
  }

  void _openCourt(
    BuildContext context,
    PublicComplex complex,
    PublicCourt court,
  ) {
    Navigator.of(context).push(
      MaterialPageRoute<void>(
        builder: (courtContext) => CourtBookingScreen(
          api: apis.bookings,
          schedule: PublicCourtSchedule(
            api: apis.publicComplex,
            courtId: court.id,
          ),
          courtId: court.id,
          courtName: court.name,
          complexName: complex.name,
          slotMinutes: CourtAvailability.defaultSlotMinutes,
          today: _deviceDate(now()),
          now: now,
          accountAccess: accountAccess,
          onLoadFailed: () => TenantGate.recheck(courtContext),
        ),
      ),
    );
  }
}

/// Local date of the device as `YYYY-MM-DD`. It stands for the date of the
/// complex: players book in their own time zone, and the api never returns
/// slots that already started.
IsoDate _deviceDate(DateTime instant) {
  final local = instant.toLocal();
  String twoDigits(int value) => value.toString().padLeft(2, '0');
  return '${local.year}-${twoDigits(local.month)}-${twoDigits(local.day)}';
}
