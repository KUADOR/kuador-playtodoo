import '../../../shared/data/json_http_client.dart';
import '../domain/public_complex.dart';
import '../domain/public_complex_api.dart';

/// Tag «Public complex» of `contracts/public-complexes.openapi.yaml` over
/// HTTP, on the host of one complex: the api reads only the schema of the
/// complex it resolves from that host. No credentials are sent.
class HttpPublicComplexApi implements PublicComplexApi {
  HttpPublicComplexApi({required this.apiBaseUrl, JsonHttpClient? client})
    : _client = client ?? JsonHttpClient();

  static const String _complexPath = '/public/complex';

  static const Map<String, PublicComplexProblemCode> _problemByCode = {
    'TENANT_UNAVAILABLE': PublicComplexProblemCode.tenantUnavailable,
    'TENANT_NOT_FOUND': PublicComplexProblemCode.tenantNotFound,
    'COURT_NOT_FOUND': PublicComplexProblemCode.courtNotFound,
    'INVALID_REQUEST': PublicComplexProblemCode.invalidRequest,
  };

  /// `±hh:mm` or `Z` at the end of an RFC 3339 instant.
  static final RegExp _utcOffset = RegExp(r'(Z|([+-])(\d{2}):(\d{2}))$');

  /// Api of the complex, for example `https://canchaselsol.playtodoo.com/api/v1`.
  final Uri apiBaseUrl;

  final JsonHttpClient _client;

  @override
  Future<PublicComplex> getComplex() async {
    final answer = await _get(apiUri(apiBaseUrl, _complexPath));
    return switch (answer.object) {
      {
            'name': String name,
            'address': String? address,
            'photos': List<Object?> photos,
            'courts': List<Object?> courts,
          } &&
          final complex =>
        PublicComplex(
          name: name,
          address: address,
          zoneName: _nameOf(complex['zone']),
          cityName: _nameOf(complex['city']),
          photos: [for (final photo in photos) _photoOf(photo)],
          courts: [for (final court in courts) _courtOf(court)],
        ),
      _ => throw _outsideTheContract,
    };
  }

  @override
  Future<CourtAvailability> getCourtAvailability({
    required String courtId,
    required String date,
  }) async {
    final answer = await _get(
      apiUri(
        apiBaseUrl,
        '/public/courts/${Uri.encodeComponent(courtId)}/availability',
        {'date': date},
      ),
    );
    return switch (answer.object) {
      {
        'courtId': String courtId,
        'date': String date,
        'slotMinutes': int slotMinutes,
        'slots': List<Object?> slots,
      } =>
        CourtAvailability(
          courtId: courtId,
          date: date,
          slotMinutes: slotMinutes,
          slots: [for (final slot in slots) _slotOf(slot)],
        ),
      _ => throw _outsideTheContract,
    };
  }

  static const PublicComplexProblem _outsideTheContract = PublicComplexProblem(
    PublicComplexProblemCode.unexpected,
  );

  Future<JsonAnswer> _get(Uri uri) async {
    final JsonAnswer answer;
    try {
      answer = await _client.get(uri);
    } on JsonHttpFailure {
      throw const PublicComplexConnectionFailure();
    }
    if (answer.isOk) return answer;
    throw PublicComplexProblem(
      _problemByCode[answer.problemCode] ?? PublicComplexProblemCode.unexpected,
    );
  }

  /// `city` and `zone` are null while the profile is incomplete.
  static String? _nameOf(Object? reference) => switch (reference) {
    {'name': String name} => name,
    null => null,
    _ => throw _outsideTheContract,
  };

  static ComplexPhoto _photoOf(Object? json) => switch (json) {
    {'id': String id, 'url': String url} => ComplexPhoto(id: id, url: url),
    _ => throw _outsideTheContract,
  };

  static PublicCourt _courtOf(Object? json) => switch (json) {
    {
      'id': String id,
      'name': String name,
      'pricePerHourCents': int? pricePerHourCents,
      'currency': String currency,
    } =>
      PublicCourt(
        id: id,
        name: name,
        pricePerHourCents: pricePerHourCents,
        currency: currency,
      ),
    _ => throw _outsideTheContract,
  };

  static PublicSlot _slotOf(Object? json) => switch (json) {
    {'start': String start, 'status': String status} => PublicSlot(
      start: _instantOf(start),
      utcOffset: _offsetOf(start),
      status: switch (status) {
        'FREE' => PublicSlotStatus.free,
        'OCCUPIED' => PublicSlotStatus.occupied,
        _ => throw _outsideTheContract,
      },
    ),
    _ => throw _outsideTheContract,
  };

  static DateTime _instantOf(String value) {
    final instant = DateTime.tryParse(value);
    if (instant == null) throw _outsideTheContract;
    return instant.toUtc();
  }

  /// The offset of the complex written in the instant: [DateTime.parse]
  /// keeps the instant but not the offset, which the slots need to show the
  /// local hour of the complex.
  static Duration _offsetOf(String value) {
    final match = _utcOffset.firstMatch(value);
    if (match == null) throw _outsideTheContract;
    if (match.group(1) == 'Z') return Duration.zero;
    final offset = Duration(
      hours: int.parse(match.group(3)!),
      minutes: int.parse(match.group(4)!),
    );
    return match.group(2) == '-' ? -offset : offset;
  }
}
