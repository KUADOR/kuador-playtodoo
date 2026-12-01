import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:playtodoo/app/app_routes.dart';
import 'package:playtodoo/app/player_search.dart';
import 'package:playtodoo/core/design/app_theme.dart';
import 'package:playtodoo/features/booking/data/account_required_bookings_api.dart';
import 'package:playtodoo/features/complex_detail/data/http_public_complex_api.dart';
import 'package:playtodoo/features/player_account/data/signed_out_player_session.dart';
import 'package:playtodoo/features/player_account/presentation/account_access.dart';
import 'package:playtodoo/features/player_account/presentation/account_pending_screen.dart';
import 'package:playtodoo/features/player_account/presentation/account_text.dart';
import 'package:playtodoo/features/tenant/data/http_tenant_api.dart';

import '../features/complex_detail/complex_detail_test_support.dart';
import '../features/complex_search/complex_search_test_support.dart';

void main() {
  testWidgets('a card opens the complex of its subdomain with apis bound to '
      'it', (tester) async {
    final clock = detailClock();
    final opened = <String>[];
    await pumpPhone(
      tester,
      PlayerSearch(
        searchApi: catalogOf([complexAt('canchas-el-sol', 1)]),
        suggestionsApi: catalogOf(const []),
        location: FakePlayerLocation(),
        apisFor: (subdomain) {
          opened.add(subdomain);
          return TestComplex(complexA, clock).apis;
        },
        accountAccess: AccountAccess(
          session: const SignedOutPlayerSession(),
          openAccount: (_, _) async {},
        ),
        now: clock.call,
      ),
    );
    await tester.pumpAndSettle();

    await tester.tap(find.text('Complejo canchas-el-sol'));
    await tester.pumpAndSettle();

    expect(opened, ['canchas-el-sol']);
    expect(find.text(complexA.name), findsWidgets);
  });

  test('the apis of a complex talk to the host of its subdomain', () {
    final apis = PlayerSearch.liveApisFor('canchas-el-sol');

    expect(
      (apis.tenant as HttpTenantApi).apiBaseUrl.host,
      'canchas-el-sol.playtodoo.com',
    );
    expect(
      (apis.publicComplex as HttpPublicComplexApi).apiBaseUrl.host,
      'canchas-el-sol.playtodoo.com',
    );
  });

  test('without a player session no booking reaches the api', () {
    const bookings = AccountRequiredBookingsApi();

    expect(
      () => bookings.createPendingBooking(courtId: 'c', start: DateTime(2026)),
      throwsStateError,
    );
  });

  testWidgets('the account entry offers no sample account', (tester) async {
    await tester.pumpWidget(
      MaterialApp(
        theme: AppTheme.light(),
        home: Builder(
          builder: (context) => TextButton(
            onPressed: () =>
                PlayerSearch.openPendingAccount(context, AccountAction.signIn),
            child: const Text('Reservar'),
          ),
        ),
      ),
    );

    await tester.tap(find.text('Reservar'));
    await tester.pumpAndSettle();

    expect(find.byType(AccountPendingScreen), findsOneWidget);
    expect(find.text(AccountText.useSampleAccount), findsNothing);
  });

  test('a release build starts on the search, with no debug tools', () {
    final routes = buildAppRoutes(enableDesignCatalog: false);

    expect(routes.keys, [AppRoutes.home]);
  });
}
