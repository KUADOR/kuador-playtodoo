import '../domain/player_session.dart';

/// Session kept in memory, until the player accounts epic brings the real
/// one. Tests and the debug preview sign the player in by hand.
class InMemoryPlayerSession implements PlayerSession {
  InMemoryPlayerSession({this.isSignedIn = false});

  @override
  bool isSignedIn;
}
