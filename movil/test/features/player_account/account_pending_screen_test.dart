import 'package:flutter_test/flutter_test.dart';
import 'package:material_ui/material_ui.dart';
import 'package:playtodoo/features/player_account/presentation/account_access.dart';
import 'package:playtodoo/features/player_account/presentation/account_pending_screen.dart';
import 'package:playtodoo/features/player_account/presentation/account_text.dart';

import '../booking/booking_test_support.dart' show pumpPhoneApp;

const String _origin = 'Horarios';

Future<void> _open(
  WidgetTester tester,
  AccountAction action, {
  VoidCallback? onUseSampleAccount,
}) async {
  await pumpPhoneApp(
    tester,
    Builder(
      builder: (context) => TextButton(
        onPressed: () => Navigator.of(context).push(
          MaterialPageRoute<void>(
            builder: (_) => AccountPendingScreen(
              action: action,
              onUseSampleAccount: onUseSampleAccount,
            ),
          ),
        ),
        child: const Text(_origin),
      ),
    ),
  );
  await tester.tap(find.text(_origin));
  await tester.pumpAndSettle();
}

void main() {
  testWidgets('says the screen arrives with its epic and goes back', (
    tester,
  ) async {
    await _open(tester, AccountAction.createAccount);

    expect(find.text(AccountText.createAccount), findsOneWidget);
    expect(find.text(AccountText.accountPending), findsOneWidget);
    expect(find.text(AccountText.useSampleAccount), findsNothing);

    await tester.tap(find.text(AccountText.goBack));
    await tester.pumpAndSettle();
    expect(find.text(_origin), findsOneWidget);
  });

  testWidgets('the sample account signs in and goes back', (tester) async {
    var signedIn = false;
    await _open(
      tester,
      AccountAction.signIn,
      onUseSampleAccount: () => signedIn = true,
    );

    expect(find.text(AccountText.signIn), findsOneWidget);
    await tester.tap(find.text(AccountText.useSampleAccount));
    await tester.pumpAndSettle();

    expect(signedIn, isTrue);
    expect(find.text(_origin), findsOneWidget);
  });
}
