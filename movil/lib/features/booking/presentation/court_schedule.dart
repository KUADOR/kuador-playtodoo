import 'package:flutter/foundation.dart';

import '../../../shared/ui/booking_calendar/calendar_types.dart';
import '../domain/bookable_court.dart';

/// The slots of one court for a range of dates, ready for the calendar.
@immutable
class CourtDays {
  const CourtDays({
    required this.slotMinutes,
    required this.timeZone,
    required this.days,
  });

  /// Length of every slot of the court.
  final int slotMinutes;

  /// Local time of the complex, to turn a selection into the instant the
  /// bookings api expects. Null when the range has no slot to book.
  final ComplexTimeZone? timeZone;
  final List<CalendarDay> days;
}

/// Where the court calendar gets its slots from (Strategy): the occupancy of
/// the signed-in player endpoints, or the public availability that needs no
/// session.
abstract interface class CourtSchedule {
  /// The days of [range], both ends included. Throws [CourtScheduleFailure].
  Future<CourtDays> loadDays(DateRange range);
}

/// The slots could not be loaded: no connection or an api problem. The
/// screen offers «Reintentar».
class CourtScheduleFailure implements Exception {
  const CourtScheduleFailure();

  @override
  String toString() => 'CourtScheduleFailure';
}
