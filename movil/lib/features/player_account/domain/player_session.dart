/// Whether the player is signed in. Sign in and account creation belong to
/// another epic; until then the app only asks this question.
abstract interface class PlayerSession {
  bool get isSignedIn;
}
