/// Global host of the api (ADR-002): what belongs to no complex, such as the
/// search of complexes and the location catalog.
abstract final class GlobalApiHost {
  /// Production api; the same host as the api's `api.<root domain>`.
  static const String productionBaseUrl = 'https://api.playtodoo.com/api/v1';

  /// Set per environment with
  /// `--dart-define=PLAYTODOO_API_URL=http://api.localhost:8000/api/v1`.
  static const String configuredBaseUrl = String.fromEnvironment(
    'PLAYTODOO_API_URL',
    defaultValue: productionBaseUrl,
  );

  static Uri get baseUrl => Uri.parse(configuredBaseUrl);
}
