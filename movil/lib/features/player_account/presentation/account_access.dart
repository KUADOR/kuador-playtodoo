import 'package:material_ui/material_ui.dart';

import '../domain/player_session.dart';

/// What the player chose in «Cuenta para reservar».
enum AccountAction { signIn, createAccount }

/// Opens sign in or account creation and completes when the player comes
/// back, signed in or not. Both actions share this single entry point until
/// the screens of the player accounts epic exist.
typedef OpenAccount = Future<void> Function(
  BuildContext context,
  AccountAction action,
);

/// What a screen needs to ask for an account before booking.
@immutable
class AccountAccess {
  const AccountAccess({required this.session, required this.openAccount});

  final PlayerSession session;
  final OpenAccount openAccount;
}
