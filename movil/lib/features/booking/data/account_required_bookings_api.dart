import '../domain/bookings_api.dart';
import '../domain/player_booking.dart';

/// Player bookings while the app has no player session (player accounts
/// epic). The api only books for a signed-in player, and the screens ask for
/// an account before any of these operations (M5), so none is ever called:
/// reaching one is a programming error and fails loudly instead of pretending
/// an answer of the api.
class AccountRequiredBookingsApi implements BookingsApi {
  const AccountRequiredBookingsApi();

  static Never _noSession(String operation) => throw StateError(
    '$operation needs a signed-in player; ask for an account first',
  );

  @override
  Future<List<OccupiedRange>> getCourtOccupancy({
    required String courtId,
    required DateTime from,
    required DateTime to,
  }) => _noSession('getCourtOccupancy');

  @override
  Future<PlayerBooking> createPendingBooking({
    required String courtId,
    required DateTime start,
    bool acknowledgeOwnOverlap = false,
  }) => _noSession('createPendingBooking');

  @override
  Future<PlayerBooking> getBooking(String bookingId) =>
      _noSession('getBooking');

  @override
  Future<PlayerBooking> confirmBooking(String bookingId) =>
      _noSession('confirmBooking');

  @override
  Future<PlayerBooking> cancelBooking(String bookingId) =>
      _noSession('cancelBooking');
}
