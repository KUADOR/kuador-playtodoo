import 'dart:async';

import 'package:flutter_test/flutter_test.dart';
import 'package:playtodoo/features/complex_search/domain/complex_search_api.dart';
import 'package:playtodoo/features/complex_search/domain/complex_summary.dart';
import 'package:playtodoo/features/complex_search/presentation/complex_pager.dart';

ComplexSummary _complex(String subdomain) => ComplexSummary(
  subdomain: subdomain,
  name: subdomain,
  address: 'Dirección',
  cityName: 'Quito',
  zoneName: 'Iñaquito',
  priceRange: null,
  coverPhotoUrl: 'https://example.test/cover',
);

ComplexPage _page(int page, List<String> subdomains, {int total = 4}) =>
    ComplexPage(
      complexes: [for (final s in subdomains) _complex(s)],
      page: page,
      total: total,
    );

void main() {
  test('loads the first page and then the next ones', () async {
    final pager = ComplexPager<ComplexPage>();

    await pager.load(
      (page) async => page == 0 ? _page(0, ['a', 'b']) : _page(1, ['c', 'd']),
    );
    expect(pager.status, PagerStatus.loaded);
    expect(pager.hasMore, isTrue);

    await pager.loadMore();
    expect(pager.complexes.map((c) => c.subdomain), ['a', 'b', 'c', 'd']);
    expect(pager.hasMore, isFalse);
  });

  test('keeps the loaded pages when the next one fails', () async {
    final pager = ComplexPager<ComplexPage>();
    await pager.load(
      (page) async =>
          page == 0 ? _page(0, ['a', 'b']) : throw const ComplexSearchFailure(),
    );

    await pager.loadMore();

    expect(pager.loadMoreFailed, isTrue);
    expect(pager.complexes, hasLength(2));
  });

  test('ignores a late answer of an older search', () async {
    final pager = ComplexPager<ComplexPage>();
    final slow = Completer<ComplexPage>();

    final older = pager.load((_) => slow.future);
    await pager.load((_) async => _page(0, ['new'], total: 1));
    slow.complete(_page(0, ['old'], total: 1));
    await older;

    expect(pager.complexes.single.subdomain, 'new');
  });

  test('reports the failure of the first page', () async {
    final pager = ComplexPager<ComplexPage>();

    await pager.load((_) async => throw const ZoneNotFound());

    expect(pager.status, PagerStatus.failed);
    expect(pager.failure, isA<ZoneNotFound>());
  });
}
