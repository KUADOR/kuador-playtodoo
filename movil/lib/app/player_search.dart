import 'package:material_ui/material_ui.dart';

import '../features/booking/data/account_required_bookings_api.dart';
import '../features/complex_detail/complex_detail_flow.dart';
import '../features/complex_detail/data/http_public_complex_api.dart';
import '../features/complex_search/data/geolocator_player_location.dart';
import '../features/complex_search/data/http_public_catalog.dart';
import '../features/complex_search/domain/complex_search_api.dart';
import '../features/complex_search/domain/player_location.dart';
import '../features/complex_search/domain/zone_suggestions_api.dart';
import '../features/complex_search/presentation/nearby_screen.dart';
import '../features/player_account/data/signed_out_player_session.dart';
import '../features/player_account/presentation/account_access.dart';
import '../features/player_account/presentation/account_pending_screen.dart';
import '../features/tenant/data/http_tenant_api.dart';
import '../features/tenant/data/tenant_hosts.dart';
import '../shared/data/global_api_host.dart';

/// The journey of the player on the real api: «Cerca de ti» (M1) or the
/// search by city or zone (M2) on the global host, then the complex (M3) and
/// the slots of a court (M4) on the host of its subdomain. Booking asks for
/// an account (M5) until players can sign in.
class PlayerSearch extends StatelessWidget {
  const PlayerSearch({
    super.key,
    required this.searchApi,
    required this.suggestionsApi,
    required this.location,
    required this.apisFor,
    required this.accountAccess,
    this.now = _deviceNow,
  });

  /// Everything on the hosts configured for this build (`GlobalApiHost`
  /// and `TenantHosts`).
  factory PlayerSearch.live({Key? key}) {
    final catalog = HttpPublicCatalog(apiBaseUrl: GlobalApiHost.baseUrl);
    return PlayerSearch(
      key: key,
      searchApi: catalog,
      suggestionsApi: catalog,
      location: const GeolocatorPlayerLocation(),
      apisFor: liveApisFor,
      accountAccess: const AccountAccess(
        session: SignedOutPlayerSession(),
        openAccount: openPendingAccount,
      ),
    );
  }

  final ComplexSearchApi searchApi;
  final ZoneSuggestionsApi suggestionsApi;
  final PlayerLocation location;
  final ComplexApis Function(String subdomain) apisFor;
  final AccountAccess accountAccess;

  /// Device clock.
  final DateTime Function() now;

  static DateTime _deviceNow() => DateTime.now().toUtc();

  /// A new set of apis bound to the host of [subdomain] each time a complex
  /// is opened.
  static ComplexApis liveApisFor(String subdomain) {
    final apiBaseUrl = TenantHosts.apiBaseUrl(subdomain);
    return ComplexApis(
      tenant: HttpTenantApi(apiBaseUrl: apiBaseUrl),
      publicComplex: HttpPublicComplexApi(apiBaseUrl: apiBaseUrl),
      bookings: const AccountRequiredBookingsApi(),
    );
  }

  /// Single entry of «Iniciar sesión» and «Crear cuenta» until the screens
  /// of the player accounts epic exist.
  static Future<void> openPendingAccount(
    BuildContext context,
    AccountAction action,
  ) {
    return Navigator.of(context, rootNavigator: true).push(
      MaterialPageRoute<void>(
        builder: (_) => AccountPendingScreen(action: action),
      ),
    );
  }

  @override
  Widget build(BuildContext context) {
    return NearbyScreen(
      searchApi: searchApi,
      suggestionsApi: suggestionsApi,
      location: location,
      onComplexSelected: (context, complex) => openComplexDetail(
        context,
        subdomain: complex.subdomain,
        apisFor: apisFor,
        accountAccess: accountAccess,
        now: now,
      ),
    );
  }
}
