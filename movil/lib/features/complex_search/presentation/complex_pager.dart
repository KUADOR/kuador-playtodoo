import 'package:flutter/foundation.dart';

import '../domain/complex_summary.dart';

/// Stage of the first page of a search.
enum PagerStatus { idle, loading, loaded, failed }

/// Loads the pages of one search, in order, for the result lists of M1 and
/// M2.
///
/// A new [load] discards whatever an older one was still waiting for, so a
/// late answer never replaces the results of the current search.
class ComplexPager<P extends ComplexPage> extends ChangeNotifier {
  Future<P> Function(int page)? _fetchPage;
  int _generation = 0;

  PagerStatus status = PagerStatus.idle;

  /// Why the first page failed, when [status] is [PagerStatus.failed].
  Object? failure;

  /// The first page, to read what the whole search reports (for example the
  /// widened radius).
  P? firstPage;

  final List<ComplexSummary> complexes = [];
  int _nextPage = 0;
  int total = 0;

  bool isLoadingMore = false;
  bool loadMoreFailed = false;

  bool get hasMore => status == PagerStatus.loaded && complexes.length < total;

  /// Starts a search with [fetchPage] (another zone or another point).
  Future<void> load(Future<P> Function(int page) fetchPage) {
    _fetchPage = fetchPage;
    return reload();
  }

  /// Runs the current search again from the first page.
  Future<void> reload() async {
    final fetchPage = _fetchPage;
    if (fetchPage == null) return;
    final generation = ++_generation;
    _clear();
    status = PagerStatus.loading;
    notifyListeners();
    try {
      final page = await fetchPage(0);
      if (generation != _generation) return;
      firstPage = page;
      _append(page);
      status = PagerStatus.loaded;
    } on Exception catch (error) {
      if (generation != _generation) return;
      failure = error;
      status = PagerStatus.failed;
    }
    notifyListeners();
  }

  /// Loads the next page; on failure the loaded ones stay.
  Future<void> loadMore() async {
    final fetchPage = _fetchPage;
    if (fetchPage == null || !hasMore || isLoadingMore) return;
    final generation = _generation;
    isLoadingMore = true;
    loadMoreFailed = false;
    notifyListeners();
    try {
      final page = await fetchPage(_nextPage);
      if (generation != _generation) return;
      _append(page);
    } on Exception {
      if (generation != _generation) return;
      loadMoreFailed = true;
    }
    isLoadingMore = false;
    notifyListeners();
  }

  /// Forgets the search, for example when the player edits the zone.
  void reset() {
    _generation++;
    _fetchPage = null;
    _clear();
    notifyListeners();
  }

  void _clear() {
    status = PagerStatus.idle;
    failure = null;
    firstPage = null;
    complexes.clear();
    _nextPage = 0;
    total = 0;
    isLoadingMore = false;
    loadMoreFailed = false;
  }

  void _append(P page) {
    complexes.addAll(page.complexes);
    total = page.total;
    _nextPage = page.page + 1;
    // An empty page means the catalog shrank under the search: stop there.
    if (page.complexes.isEmpty) total = complexes.length;
  }
}
