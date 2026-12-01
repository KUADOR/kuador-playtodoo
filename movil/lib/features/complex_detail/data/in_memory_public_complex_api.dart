import 'package:flutter/foundation.dart';

import '../../booking/domain/bookable_court.dart';
import '../../booking/domain/player_booking.dart';
import '../domain/public_complex.dart';
import '../domain/public_complex_api.dart';

/// Ranges taken on a court within `[from, to)`, UTC: the bookings and blocks
/// the public availability reads.
typedef OccupancyLookup = Future<List<OccupiedRange>> Function(
  String courtId,
  DateTime from,
  DateTime to,
);

/// Daily opening hours of a court, from local midnight of the complex.
@immutable
class CourtHours {
  const CourtHours({required this.opensAt, required this.closesAt});

  final Duration opensAt;
  final Duration closesAt;
}

/// Mock of the public endpoints of one complex
/// (`contracts/public-complexes.openapi.yaml`), used until the app talks to
/// the real `api` (PLATODO-149). It keeps the contract rules: only the courts
/// of this complex exist, a slot is occupied when any range overlaps it, and
/// slots that already started are not returned.
class InMemoryPublicComplexApi implements PublicComplexApi {
  InMemoryPublicComplexApi({
    required this.complex,
    required this.courtHours,
    required this.utcOffset,
    required this._now,
    required this._occupancy,
    this.slotMinutes = CourtAvailability.defaultSlotMinutes,
    this.latency = Duration.zero,
  });

  final PublicComplex complex;

  /// Opening hours by court id; a court missing here does not exist.
  final Map<String, CourtHours> courtHours;

  /// Fixed offset of the complex, as in the contract examples.
  final Duration utcOffset;
  final int slotMinutes;

  /// Delay of every answer, to see the loading states while trying the app.
  final Duration latency;

  final DateTime Function() _now;
  final OccupancyLookup _occupancy;

  /// Makes the next calls fail as if the device were offline.
  bool isOffline = false;

  /// Makes the next calls answer this problem, for example when the complex
  /// is suspended.
  PublicComplexProblemCode? problem;

  /// Courts whose availability was requested, in order, so tests can check
  /// that only this complex is read.
  final List<String> requestedCourtIds = [];

  @override
  Future<PublicComplex> getComplex() async {
    await _respond();
    return complex;
  }

  @override
  Future<CourtAvailability> getCourtAvailability({
    required String courtId,
    required String date,
  }) async {
    requestedCourtIds.add(courtId);
    await _respond();
    final hours = courtHours[courtId];
    if (hours == null) {
      throw const PublicComplexProblem(PublicComplexProblemCode.courtNotFound);
    }
    final timeZone = ComplexTimeZone(utcOffset: utcOffset);
    final dayStart = timeZone.toUtc(date, Duration.zero);
    final occupied = await _occupancy(
      courtId,
      dayStart,
      dayStart.add(const Duration(days: 1)),
    );
    final now = _now();
    final length = Duration(minutes: slotMinutes);
    return CourtAvailability(
      courtId: courtId,
      date: date,
      slotMinutes: slotMinutes,
      slots: [
        for (final start in _slotStarts(hours, length))
          if (timeZone.toUtc(date, start).isAfter(now))
            _slot(timeZone.toUtc(date, start), length, occupied),
      ],
    );
  }

  PublicSlot _slot(
    DateTime start,
    Duration length,
    List<OccupiedRange> occupied,
  ) => PublicSlot(
    start: start,
    utcOffset: utcOffset,
    status: occupied.any((range) => range.overlaps(start, start.add(length)))
        ? PublicSlotStatus.occupied
        : PublicSlotStatus.free,
  );

  static Iterable<Duration> _slotStarts(
    CourtHours hours,
    Duration length,
  ) sync* {
    for (
      var start = hours.opensAt;
      start + length <= hours.closesAt;
      start += length
    ) {
      yield start;
    }
  }

  Future<void> _respond() async {
    if (latency > Duration.zero) {
      await Future<void>.delayed(latency);
    }
    if (isOffline) {
      throw const PublicComplexConnectionFailure();
    }
    final problem = this.problem;
    if (problem != null) {
      throw PublicComplexProblem(problem);
    }
  }
}
