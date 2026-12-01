import 'dart:async';
import 'dart:convert';
import 'dart:io';

/// The request got no HTTP answer: no connection, a refused socket, a broken
/// answer or no answer within the timeout.
class JsonHttpFailure implements Exception {
  const JsonHttpFailure();

  @override
  String toString() => 'JsonHttpFailure';
}

/// An HTTP answer with its body decoded as JSON.
class JsonAnswer {
  const JsonAnswer({required this.statusCode, required this.json});

  final int statusCode;

  /// The decoded body, or null when it is not JSON (for example a proxy
  /// error page).
  final Object? json;

  bool get isOk => statusCode == HttpStatus.ok;

  /// The body as an object, or null when it is not one.
  Map<String, Object?>? get object =>
      json is Map<String, Object?> ? json as Map<String, Object?> : null;

  /// The stable `code` of a Problem Details body, if any.
  String? get problemCode {
    final code = object?['code'];
    return code is String ? code : null;
  }
}

/// `GET` of the public endpoints of the api, which need no session: no
/// credentials are sent. Every adapter maps the [JsonAnswer] to its own
/// domain, so an answer outside the contract is never guessed here.
class JsonHttpClient {
  JsonHttpClient({HttpClient? httpClient, this.timeout = defaultTimeout})
    : _httpClient = httpClient ?? HttpClient();

  static const Duration defaultTimeout = Duration(seconds: 10);
  static const String _acceptedTypes =
      'application/json, application/problem+json';

  /// Longest wait for an answer before the request counts as failed.
  final Duration timeout;

  final HttpClient _httpClient;

  /// Throws [JsonHttpFailure] when there is no HTTP answer.
  Future<JsonAnswer> get(Uri uri) async {
    try {
      return await _get(uri).timeout(timeout);
    } on IOException {
      throw const JsonHttpFailure();
    } on TimeoutException {
      throw const JsonHttpFailure();
    }
  }

  Future<JsonAnswer> _get(Uri uri) async {
    final request = await _httpClient.getUrl(uri);
    request.headers.set(HttpHeaders.acceptHeader, _acceptedTypes);
    final response = await request.close();
    final body = await response.transform(utf8.decoder).join();
    return JsonAnswer(statusCode: response.statusCode, json: _decode(body));
  }

  static Object? _decode(String body) {
    try {
      return jsonDecode(body);
    } on FormatException {
      // Not JSON: each adapter reports it as an answer outside the contract.
      return null;
    }
  }
}

/// Appends [path] and [query] to [baseUrl], keeping its own path
/// (`https://api.playtodoo.com/api/v1` + `/public/...`).
Uri apiUri(Uri baseUrl, String path, [Map<String, String>? query]) =>
    baseUrl.replace(path: '${baseUrl.path}$path', queryParameters: query);
