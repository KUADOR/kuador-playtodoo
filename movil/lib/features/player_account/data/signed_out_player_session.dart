import '../domain/player_session.dart';

/// The session of the app while players cannot sign in yet (player accounts
/// epic): nobody is ever signed in, so booking always asks for an account
/// first (M5).
class SignedOutPlayerSession implements PlayerSession {
  const SignedOutPlayerSession();

  @override
  bool get isSignedIn => false;
}
