import 'package:flutter/semantics.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/design/tokens.g.dart';
import '../../../shared/ui/app_button.dart';
import '../../../shared/ui/app_complex_card.dart';
import '../../../shared/ui/app_notice.dart';
import '../domain/complex_summary.dart';
import 'complex_pager.dart';
import 'complex_search_text.dart';

/// Opens the detail of a complex picked in the search (M3).
typedef ComplexSelected = void Function(
  BuildContext context,
  ComplexSummary complex,
);

/// Scrollable results of a search (M1 and M2): [header] on top, then the
/// complex cards of [pager] with its loading, empty and failed states. The
/// next page loads when the player scrolls near the end.
class ComplexResultsView extends StatefulWidget {
  const ComplexResultsView({
    super.key,
    required this.pager,
    required this.header,
    required this.loadingLabel,
    required this.emptyView,
    required this.failureView,
    required this.onSelected,
  });

  final ComplexPager pager;
  final List<Widget> header;

  /// Read while the first page loads.
  final String loadingLabel;
  final Widget emptyView;
  final Widget Function(Object? failure) failureView;
  final ValueChanged<ComplexSummary> onSelected;

  @override
  State<ComplexResultsView> createState() => _ComplexResultsViewState();
}

class _ComplexResultsViewState extends State<ComplexResultsView> {
  static const int _skeletonCount = 3;

  /// Distance to the end of the list at which the next page is requested.
  static const double _loadMoreThreshold = 600;

  final ScrollController _scroll = ScrollController();
  late PagerStatus _lastStatus = widget.pager.status;

  @override
  void initState() {
    super.initState();
    _scroll.addListener(_loadMoreNearEnd);
    widget.pager.addListener(_onPagerChanged);
  }

  @override
  void didUpdateWidget(covariant ComplexResultsView oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.pager != widget.pager) {
      oldWidget.pager.removeListener(_onPagerChanged);
      widget.pager.addListener(_onPagerChanged);
    }
  }

  @override
  void dispose() {
    widget.pager.removeListener(_onPagerChanged);
    _scroll.dispose();
    super.dispose();
  }

  void _onPagerChanged() {
    final pager = widget.pager;
    final justLoaded =
        _lastStatus == PagerStatus.loading &&
        pager.status == PagerStatus.loaded;
    _lastStatus = pager.status;
    if (justLoaded && pager.total > 0) _announce(complexCount(pager.total));
    setState(() {});
    // A first page shorter than the screen cannot be scrolled to load more.
    WidgetsBinding.instance.addPostFrameCallback((_) => _loadMoreNearEnd());
  }

  /// Results are announced without moving the focus.
  void _announce(String message) {
    if (!mounted) return;
    SemanticsService.sendAnnouncement(
      View.of(context),
      message,
      Directionality.of(context),
    );
  }

  void _loadMoreNearEnd() {
    if (!mounted || !_scroll.hasClients) return;
    if (widget.pager.loadMoreFailed) return;
    if (_scroll.position.extentAfter < _loadMoreThreshold) {
      widget.pager.loadMore();
    }
  }

  @override
  Widget build(BuildContext context) {
    final pager = widget.pager;
    return CustomScrollView(
      controller: _scroll,
      physics: const AlwaysScrollableScrollPhysics(),
      slivers: [
        SliverPadding(
          padding: const EdgeInsets.fromLTRB(
            AppTokens.space4,
            AppTokens.space4,
            AppTokens.space4,
            0,
          ),
          sliver: SliverList.list(children: widget.header),
        ),
        SliverPadding(
          padding: const EdgeInsets.all(AppTokens.space4),
          sliver: SliverList.list(children: _body(pager)),
        ),
      ],
    );
  }

  List<Widget> _body(ComplexPager pager) => switch (pager.status) {
    PagerStatus.idle => const [],
    PagerStatus.loading => [
      for (var i = 0; i < _skeletonCount; i++)
        _spaced(
          AppComplexCardSkeleton(label: i == 0 ? widget.loadingLabel : null),
        ),
    ],
    PagerStatus.failed => [widget.failureView(pager.failure)],
    PagerStatus.loaded when pager.complexes.isEmpty => [widget.emptyView],
    PagerStatus.loaded => [
      for (final complex in pager.complexes)
        _spaced(
          AppComplexCard(
            key: ValueKey(complex.subdomain),
            name: complex.name,
            address: complex.address,
            priceText: formatPriceRange(complex.priceRange),
            distanceText: complex.distanceKm == null
                ? null
                : formatDistance(complex.distanceKm!),
            photoUrl: complex.coverPhotoUrl,
            semanticLabel: describeComplexCard(complex),
            onTap: () => widget.onSelected(complex),
          ),
        ),
      if (pager.isLoadingMore)
        _spaced(
          const AppComplexCardSkeleton(label: ComplexSearchText.loadingMore),
        ),
      if (pager.loadMoreFailed)
        AppNotice(
          tone: AppNoticeTone.error,
          message: ComplexSearchText.loadMoreFailed,
          action: AppButton(
            label: ComplexSearchText.retry,
            variant: AppButtonVariant.secondary,
            onPressed: pager.loadMore,
          ),
        ),
    ],
  };

  static Widget _spaced(Widget card) => Padding(
    padding: const EdgeInsets.only(bottom: AppTokens.space4),
    child: card,
  );
}
