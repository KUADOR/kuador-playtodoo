import 'dart:convert';
import 'dart:io';

/// A real HTTP server on the loopback interface that answers each path with
/// the status and JSON body set for it (`404` with no body otherwise), and
/// remembers every request.
class FakeApiHost {
  FakeApiHost._(this._server);

  final HttpServer _server;
  final Map<String, (int, String)> _answers = {};
  final List<HttpRequest> requests = [];

  static Future<FakeApiHost> start() async {
    final host = FakeApiHost._(
      await HttpServer.bind(InternetAddress.loopbackIPv4, 0),
    );
    host._server.listen(host._answer);
    return host;
  }

  Uri get apiBaseUrl => Uri.parse('http://127.0.0.1:${_server.port}/api/v1');

  /// Answers `/api/v1[path]` with [status] and [json].
  void answer(String path, Object? json, {int status = HttpStatus.ok}) =>
      _answers['/api/v1$path'] = (status, jsonEncode(json));

  /// Answers `/api/v1[path]` with a Problem Details of [code].
  void answerProblem(String path, int status, String code) => answer(path, {
    'type': 'about:blank',
    'title': code,
    'status': status,
    'code': code,
  }, status: status);

  /// Answers `/api/v1[path]` with a body that is not JSON.
  void answerText(String path, int status, String text) =>
      _answers['/api/v1$path'] = (status, text);

  Future<void> _answer(HttpRequest request) async {
    requests.add(request);
    final (status, body) =
        _answers[request.uri.path] ?? (HttpStatus.notFound, '');
    request.response
      ..statusCode = status
      ..headers.contentType = ContentType.json
      ..write(body);
    await request.response.close();
  }

  Future<void> close() => _server.close(force: true);
}
