import 'package:material_ui/material_ui.dart';

import '../../../core/design/app_icon.dart';
import '../../../core/design/tokens.g.dart';
import '../../../shared/ui/app_button.dart';
import '../../../shared/ui/app_focus_ring.dart';
import '../../../shared/ui/app_notice.dart';
import '../domain/complex_search_api.dart';
import '../domain/complex_summary.dart';
import '../domain/player_location.dart';
import '../domain/zone_suggestions_api.dart';
import 'complex_pager.dart';
import 'complex_results_view.dart';
import 'complex_search_text.dart';
import 'readable_width.dart';
import 'search_problem.dart';
import 'zone_search_screen.dart';

/// M1 · Cerca de ti: visible complexes near the player, ordered by distance,
/// from the global catalog. Without location the player can search by city
/// or zone (M2).
class NearbyScreen extends StatefulWidget {
  const NearbyScreen({
    super.key,
    required this.searchApi,
    required this.suggestionsApi,
    required this.location,
    required this.onComplexSelected,
    this.pageSize = ComplexSearchApi.defaultPageSize,
  });

  final ComplexSearchApi searchApi;
  final ZoneSuggestionsApi suggestionsApi;
  final PlayerLocation location;
  final ComplexSelected onComplexSelected;
  final int pageSize;

  @override
  State<NearbyScreen> createState() => _NearbyScreenState();
}

enum _Stage { checking, intro, results }

class _NearbyScreenState extends State<NearbyScreen>
    with WidgetsBindingObserver {
  final ComplexPager<NearbyComplexPage> _pager = ComplexPager();

  _Stage _stage = _Stage.checking;
  bool _permissionBlocked = false;

  @override
  void initState() {
    super.initState();
    WidgetsBinding.instance.addObserver(this);
    _pager.addListener(_onPagerChanged);
    _start();
  }

  @override
  void dispose() {
    WidgetsBinding.instance.removeObserver(this);
    _pager
      ..removeListener(_onPagerChanged)
      ..dispose();
    super.dispose();
  }

  /// The header shows what the first page reports (the widened radius).
  void _onPagerChanged() => setState(() {});

  /// Back from the settings of the phone: the permission or the location may
  /// have been turned on there.
  @override
  void didChangeAppLifecycleState(AppLifecycleState state) {
    if (state != AppLifecycleState.resumed) return;
    if (_stage == _Stage.intro && _permissionBlocked) {
      _start();
    } else if (_pager.failure is LocationServiceDisabled) {
      _search();
    }
  }

  Future<void> _start() async {
    final status = await widget.location.checkPermission();
    if (!mounted) return;
    if (status == LocationPermissionStatus.granted) {
      await _search();
      return;
    }
    setState(() {
      _stage = _Stage.intro;
      _permissionBlocked = status == LocationPermissionStatus.blocked;
    });
  }

  /// «Usar mi ubicación»: asks for the permission and searches; a denial
  /// goes straight to the search by city or zone, without an error.
  Future<void> _useMyLocation() async {
    final status = await widget.location.requestPermission();
    if (!mounted) return;
    if (status == LocationPermissionStatus.granted) {
      await _search();
      return;
    }
    setState(() {
      _stage = _Stage.intro;
      _permissionBlocked = status == LocationPermissionStatus.blocked;
    });
    await _openZoneSearch();
  }

  /// One position per search, so every page is measured from the same point.
  Future<void> _search() {
    setState(() => _stage = _Stage.results);
    final position = widget.location.currentPosition();
    return _pager.load(_searchFrom(position));
  }

  Future<NearbyComplexPage> Function(int page) _searchFrom(
    Future<GeoPoint> position,
  ) =>
      (page) async => widget.searchApi.searchNearby(
        from: await position,
        page: page,
        size: widget.pageSize,
      );

  Future<void> _openZoneSearch() async {
    final outcome = await Navigator.of(context).push<ZoneSearchOutcome>(
      MaterialPageRoute(
        builder: (_) => ZoneSearchScreen(
          searchApi: widget.searchApi,
          suggestionsApi: widget.suggestionsApi,
          location: widget.location,
          onComplexSelected: widget.onComplexSelected,
          pageSize: widget.pageSize,
        ),
      ),
    );
    if (outcome == ZoneSearchOutcome.useMyLocation && mounted) {
      await _useMyLocation();
    }
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: SafeArea(
        child: ReadableWidth(
          child: switch (_stage) {
            _Stage.checking => const SizedBox.shrink(),
            _Stage.intro => _LocationIntro(
              permissionBlocked: _permissionBlocked,
              onUseMyLocation: _useMyLocation,
              onOpenSettings: widget.location.openAppSettings,
              onSearchByZone: _openZoneSearch,
            ),
            _Stage.results => RefreshIndicator(
              onRefresh: _search,
              child: ComplexResultsView(
                pager: _pager,
                header: _header(context),
                loadingLabel: ComplexSearchText.searchingNearby,
                emptyView: SearchProblem(
                  tone: AppNoticeTone.warning,
                  message: ComplexSearchText.nearbyEmpty,
                  actions: [_searchByZoneButton(AppButtonVariant.primary)],
                ),
                failureView: _failureView,
                onSelected: (complex) =>
                    widget.onComplexSelected(context, complex),
              ),
            ),
          },
        ),
      ),
    );
  }

  List<Widget> _header(BuildContext context) {
    final page = _pager.firstPage;
    return [
      Semantics(
        header: true,
        child: Text(
          ComplexSearchText.nearbyTitle,
          style: Theme.of(context).textTheme.headlineMedium,
        ),
      ),
      const SizedBox(height: AppTokens.space4),
      _ZoneSearchEntry(onTap: _openZoneSearch),
      if (page != null && page.radiusExpanded && page.total > 0) ...[
        const SizedBox(height: AppTokens.space4),
        const AppNotice(
          tone: AppNoticeTone.info,
          message: ComplexSearchText.radiusExpanded,
        ),
      ],
    ];
  }

  Widget _failureView(Object? failure) => switch (failure) {
    LocationServiceDisabled() => SearchProblem(
      tone: AppNoticeTone.warning,
      message: ComplexSearchText.locationOff,
      actions: [
        AppButton(
          label: ComplexSearchText.turnLocationOn,
          onPressed: widget.location.openLocationSettings,
        ),
        _searchByZoneButton(AppButtonVariant.secondary),
      ],
    ),
    LocationUnavailable() => SearchProblem(
      tone: AppNoticeTone.error,
      message: ComplexSearchText.locationUnavailable,
      actions: [
        AppButton(label: ComplexSearchText.retry, onPressed: _search),
        _searchByZoneButton(AppButtonVariant.secondary),
      ],
    ),
    _ => SearchProblem(
      tone: AppNoticeTone.error,
      message: ComplexSearchText.nearbyFailed,
      actions: [AppButton(label: ComplexSearchText.retry, onPressed: _search)],
    ),
  };

  Widget _searchByZoneButton(AppButtonVariant variant) => AppButton(
    label: ComplexSearchText.searchByZone,
    variant: variant,
    onPressed: _openZoneSearch,
  );
}

/// Before asking for the permission: why the location is used, and the
/// alternative of searching by city or zone.
class _LocationIntro extends StatelessWidget {
  const _LocationIntro({
    required this.permissionBlocked,
    required this.onUseMyLocation,
    required this.onOpenSettings,
    required this.onSearchByZone,
  });

  final bool permissionBlocked;
  final VoidCallback onUseMyLocation;
  final VoidCallback onOpenSettings;
  final VoidCallback onSearchByZone;

  @override
  Widget build(BuildContext context) {
    final textTheme = Theme.of(context).textTheme;
    return ListView(
      padding: const EdgeInsets.all(AppTokens.space4),
      children: [
        Semantics(
          header: true,
          child: Text(
            ComplexSearchText.introTitle,
            style: textTheme.headlineMedium,
          ),
        ),
        const SizedBox(height: AppTokens.space3),
        Text(ComplexSearchText.introBody, style: textTheme.bodyLarge),
        const SizedBox(height: AppTokens.space5),
        if (permissionBlocked) ...[
          AppNotice(
            tone: AppNoticeTone.warning,
            message: ComplexSearchText.permissionBlocked,
            action: AppButton(
              label: ComplexSearchText.openSettings,
              variant: AppButtonVariant.secondary,
              onPressed: onOpenSettings,
            ),
          ),
          const SizedBox(height: AppTokens.space4),
        ] else ...[
          AppButton(
            label: ComplexSearchText.useMyLocation,
            leadingIcon: AppIcons.locate,
            onPressed: onUseMyLocation,
          ),
          const SizedBox(height: AppTokens.space3),
        ],
        AppButton(
          label: ComplexSearchText.searchByZone,
          variant: AppButtonVariant.secondary,
          leadingIcon: AppIcons.search,
          onPressed: onSearchByZone,
        ),
      ],
    );
  }
}

/// Access with the look of a field that opens M2.
class _ZoneSearchEntry extends StatelessWidget {
  const _ZoneSearchEntry({required this.onTap});

  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final muted = theme.colorScheme.onSurfaceVariant;
    final radius = BorderRadius.circular(AppTokens.radiusMd);
    return Semantics(
      button: true,
      label: ComplexSearchText.searchByZone,
      child: ExcludeSemantics(
        child: AppFocusRing(
          borderRadius: radius,
          child: Material(
            color: theme.colorScheme.surface,
            shape: RoundedRectangleBorder(
              borderRadius: radius,
              side: BorderSide(color: muted, width: AppTokens.borderWidthSm),
            ),
            child: InkWell(
              onTap: onTap,
              borderRadius: radius,
              child: ConstrainedBox(
                constraints: const BoxConstraints(
                  minHeight: AppTokens.sizeTouchMin,
                ),
                child: Padding(
                  padding: const EdgeInsets.symmetric(
                    horizontal: AppTokens.space3,
                    vertical: AppTokens.space3,
                  ),
                  child: Row(
                    children: [
                      AppIcon(AppIcons.search, color: muted),
                      const SizedBox(width: AppTokens.space2),
                      Expanded(
                        child: Text(
                          ComplexSearchText.searchByZone,
                          style: theme.textTheme.bodyLarge?.copyWith(
                            color: muted,
                          ),
                        ),
                      ),
                    ],
                  ),
                ),
              ),
            ),
          ),
        ),
      ),
    );
  }
}
