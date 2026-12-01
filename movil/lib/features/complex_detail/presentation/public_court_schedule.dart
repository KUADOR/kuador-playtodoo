import '../../../shared/ui/booking_calendar/calendar_dates.dart';
import '../../../shared/ui/booking_calendar/calendar_types.dart';
import '../../booking/domain/bookable_court.dart';
import '../../booking/presentation/court_schedule.dart';
import '../domain/public_complex.dart';
import '../domain/public_complex_api.dart';

/// [CourtSchedule] from the public availability of one court, which needs no
/// session.
///
/// The contract answers one date per request, so the dates of the range are
/// requested in parallel: 1 in the day view, 7 in the week view and up to 31
/// in the month view.
class PublicCourtSchedule implements CourtSchedule {
  const PublicCourtSchedule({required this.api, required this.courtId});

  final PublicComplexApi api;
  final String courtId;

  @override
  Future<CourtDays> loadDays(DateRange range) async {
    try {
      final availabilities = await Future.wait([
        for (final date in datesBetween(range.from, range.to))
          api.getCourtAvailability(courtId: courtId, date: date),
      ]);
      return _toCourtDays(availabilities);
    } on PublicComplexProblem {
      throw const CourtScheduleFailure();
    } on PublicComplexConnectionFailure {
      throw const CourtScheduleFailure();
    }
  }

  static CourtDays _toCourtDays(List<CourtAvailability> availabilities) {
    final firstSlot = availabilities
        .expand((availability) => availability.slots)
        .firstOrNull;
    return CourtDays(
      slotMinutes: availabilities.first.slotMinutes,
      timeZone: firstSlot == null
          ? null
          : ComplexTimeZone(utcOffset: firstSlot.utcOffset),
      days: [
        for (final availability in availabilities)
          CalendarDay(
            date: availability.date,
            slots: [
              for (final slot in availability.slots)
                CalendarSlot(
                  start: _localTime(slot),
                  availability: slot.status == PublicSlotStatus.free
                      ? SlotAvailability.available
                      : SlotAvailability.occupied,
                ),
            ],
          ),
      ],
    );
  }

  /// `18:00`: the wall-clock of the complex when the slot starts.
  static LocalTime _localTime(PublicSlot slot) {
    final local = slot.start.toUtc().add(slot.utcOffset);
    String twoDigits(int value) => value.toString().padLeft(2, '0');
    return '${twoDigits(local.hour)}:${twoDigits(local.minute)}';
  }
}
