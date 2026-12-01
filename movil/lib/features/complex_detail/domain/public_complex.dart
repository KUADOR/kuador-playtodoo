import 'package:flutter/foundation.dart';

/// A photo of the complex (`Photo` of
/// `contracts/public-complexes.openapi.yaml`), served on the host of the
/// complex.
@immutable
class ComplexPhoto {
  const ComplexPhoto({required this.id, required this.url});

  final String id;
  final String url;
}

/// An active court with its price per hour (`PublicCourt`).
@immutable
class PublicCourt {
  const PublicCourt({
    required this.id,
    required this.name,
    required this.pricePerHourCents,
    required this.currency,
  });

  final String id;
  final String name;

  /// Cents of [currency] per hour; null while the court has no price.
  final int? pricePerHourCents;

  /// ISO 4217 code. Always `USD` in the MVP.
  final String currency;
}

/// Public detail of the complex resolved from the subdomain
/// (`PublicComplex`). Read only from the schema of that complex.
@immutable
class PublicComplex {
  const PublicComplex({
    required this.name,
    required this.address,
    required this.zoneName,
    required this.cityName,
    required this.photos,
    required this.courts,
  });

  final String name;

  /// Null while the profile is incomplete.
  final String? address;
  final String? zoneName;
  final String? cityName;

  /// In display order, the cover first.
  final List<ComplexPhoto> photos;

  /// Active courts, ordered by name.
  final List<PublicCourt> courts;
}

/// Whether a slot can be chosen (`SlotStatus`).
enum PublicSlotStatus { free, occupied }

/// A slot of a court (`Slot`). The contract gives instants with the offset of
/// the complex, so the local wall-clock is kept next to the instant.
@immutable
class PublicSlot {
  const PublicSlot({
    required this.start,
    required this.utcOffset,
    required this.status,
  });

  /// UTC instant the slot starts.
  final DateTime start;

  /// Offset of the complex at [start].
  final Duration utcOffset;
  final PublicSlotStatus status;
}

/// The slots of a court on one local date (`CourtAvailability`). Slots that
/// already started are never returned.
@immutable
class CourtAvailability {
  const CourtAvailability({
    required this.courtId,
    required this.date,
    required this.slotMinutes,
    required this.slots,
  });

  /// Slot length by default (decision D14), until the api tells a court's
  /// own.
  static const int defaultSlotMinutes = 60;

  final String courtId;

  /// Local date of the complex, `YYYY-MM-DD`.
  final String date;
  final int slotMinutes;

  /// Ordered by start.
  final List<PublicSlot> slots;
}
