import 'package:material_ui/material_ui.dart';

import '../../../shared/ui/app_button.dart';
import '../../../shared/ui/app_notice.dart';
import 'account_access.dart';
import 'account_text.dart';

/// M5 · «Cuenta para reservar»: the player needs an account to book the slot
/// described by [selectionText]. Nothing is created or held.
///
/// Completes with the chosen [AccountAction], or null for «Ahora no», the
/// close gesture or the back button.
Future<AccountAction?> showAccountRequiredSheet(
  BuildContext context, {
  required String selectionText,
}) {
  return showAppNoticeSheet<AccountAction?>(
    context: context,
    tone: AppNoticeTone.info,
    title: AccountText.accountRequiredTitle,
    message: selectionText,
    details: const Text(AccountText.slotNotHeld),
    actions: const [
      AppNoticeAction(label: AccountText.signIn, value: AccountAction.signIn),
      AppNoticeAction(
        label: AccountText.createAccount,
        value: AccountAction.createAccount,
        variant: AppButtonVariant.secondary,
      ),
      AppNoticeAction(
        label: AccountText.notNow,
        value: null,
        variant: AppButtonVariant.text,
      ),
    ],
  );
}
