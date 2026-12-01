import 'dart:io';

import '../../../shared/data/json_http_client.dart';
import '../domain/tenant_api.dart';

/// `GET /tenant` (`contracts/tenancy.openapi.yaml` · `getTenantState`) over
/// HTTP, on the host of one complex. The endpoint is public: no credentials
/// are sent.
class HttpTenantApi implements TenantApi {
  HttpTenantApi({
    required this.apiBaseUrl,
    HttpClient? httpClient,
    Duration timeout = defaultTimeout,
  }) : _client = JsonHttpClient(httpClient: httpClient, timeout: timeout);

  static const Duration defaultTimeout = JsonHttpClient.defaultTimeout;
  static const String _tenantPath = '/tenant';

  /// Problem codes that are an answer about the complex, not a failure of
  /// the check.
  static const Map<String, TenantAccess> _accessByProblemCode = {
    'TENANT_UNAVAILABLE': UnavailableTenant(),
    'TENANT_NOT_FOUND': TenantNotFound(),
  };

  /// Api of the complex, for example `https://canchaselsol.playtodoo.com/api/v1`.
  final Uri apiBaseUrl;

  final JsonHttpClient _client;

  @override
  Future<TenantAccess> getTenantAccess() async {
    try {
      return _accessOf(await _client.get(apiUri(apiBaseUrl, _tenantPath)));
    } on JsonHttpFailure {
      throw const TenantCheckFailure();
    }
  }

  /// Any answer outside the contract (for example a proxy error page) is a
  /// failed check: the state of the complex is never guessed.
  static TenantAccess _accessOf(JsonAnswer answer) {
    if (answer.isOk) {
      final displayName = answer.object?['displayName'];
      if (displayName is String) return ActiveTenant(displayName: displayName);
      throw const TenantCheckFailure();
    }
    final access = _accessByProblemCode[answer.problemCode];
    if (access == null) throw const TenantCheckFailure();
    return access;
  }
}
