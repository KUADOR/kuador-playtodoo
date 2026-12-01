import 'package:material_ui/material_ui.dart';

import '../../../core/design/tokens.g.dart';
import '../../../shared/ui/app_button.dart';
import 'account_access.dart';
import 'account_text.dart';

/// Stand-in for sign in and account creation, until the player accounts epic
/// brings their screens. The debug preview can sign in with a sample account
/// to try the way back to the slots.
class AccountPendingScreen extends StatelessWidget {
  const AccountPendingScreen({
    super.key,
    required this.action,
    this.onUseSampleAccount,
  });

  final AccountAction action;

  /// Signs in with a sample account; hidden when null.
  final VoidCallback? onUseSampleAccount;

  String get _title => switch (action) {
    AccountAction.signIn => AccountText.signIn,
    AccountAction.createAccount => AccountText.createAccount,
  };

  @override
  Widget build(BuildContext context) {
    final navigator = Navigator.of(context);
    return Scaffold(
      appBar: AppBar(title: Text(_title)),
      body: SafeArea(
        child: ListView(
          padding: const EdgeInsets.all(AppTokens.space4),
          children: [
            const Text(AccountText.accountPending),
            if (onUseSampleAccount != null) ...[
              const SizedBox(height: AppTokens.space5),
              AppButton(
                label: AccountText.useSampleAccount,
                onPressed: () {
                  onUseSampleAccount!();
                  navigator.pop();
                },
              ),
            ],
            const SizedBox(height: AppTokens.space3),
            AppButton(
              label: AccountText.goBack,
              variant: AppButtonVariant.secondary,
              onPressed: navigator.pop,
            ),
          ],
        ),
      ),
    );
  }
}
