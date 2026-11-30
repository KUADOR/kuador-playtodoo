import '../../../shared/ui/booking_calendar/calendar_types.dart';
import '../domain/bookable_court.dart';
import '../domain/booking_failures.dart';
import '../domain/bookings_api.dart';
import 'court_calendar_days.dart';
import 'court_schedule.dart';

/// [CourtSchedule] from `GET /courts/{courtId}/occupancy` of the player
/// endpoints, with the opening hours of [court].
class OccupancyCourtSchedule implements CourtSchedule {
  const OccupancyCourtSchedule({
    required this.api,
    required this.court,
    required this.timeZone,
  });

  final BookingsApi api;
  final BookableCourt court;
  final ComplexTimeZone timeZone;

  @override
  Future<CourtDays> loadDays(DateRange range) async {
    final window = occupancyWindow(range, timeZone);
    try {
      final occupied = await api.getCourtOccupancy(
        courtId: court.id,
        from: window.from,
        to: window.to,
      );
      return CourtDays(
        slotMinutes: court.slotDurationMinutes,
        timeZone: timeZone,
        days: buildCourtCalendarDays(
          court: court,
          timeZone: timeZone,
          range: range,
          occupied: occupied,
        ),
      );
    } on BookingProblem {
      throw const CourtScheduleFailure();
    } on BookingConnectionFailure {
      throw const CourtScheduleFailure();
    }
  }
}
