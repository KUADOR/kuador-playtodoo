import 'public_complex.dart';

/// Stable `code` of the Problem Details the public detail handles
/// (`ProblemCode` of `contracts/public-complexes.openapi.yaml`). Any other
/// code is [unexpected].
enum PublicComplexProblemCode {
  tenantUnavailable,
  tenantNotFound,
  courtNotFound,
  invalidRequest,
  unexpected,
}

/// The api answered with a Problem Details `code`. The text the player reads
/// is chosen by the screen, never taken from the api.
class PublicComplexProblem implements Exception {
  const PublicComplexProblem(this.code);

  final PublicComplexProblemCode code;

  @override
  String toString() => 'PublicComplexProblem($code)';
}

/// The api could not be reached or did not answer.
class PublicComplexConnectionFailure implements Exception {
  const PublicComplexConnectionFailure();

  @override
  String toString() => 'PublicComplexConnectionFailure';
}

/// Public endpoints of one complex (tag «Public complex» of
/// `contracts/public-complexes.openapi.yaml`), on the host of its subdomain.
/// No session is needed. An instance talks to a single complex, so the data
/// of one complex can never be mixed with another.
///
/// Every method throws [PublicComplexProblem] or
/// [PublicComplexConnectionFailure].
abstract interface class PublicComplexApi {
  /// `GET /public/complex`.
  Future<PublicComplex> getComplex();

  /// `GET /public/courts/{courtId}/availability?date=`.
  Future<CourtAvailability> getCourtAvailability({
    required String courtId,
    required String date,
  });
}
