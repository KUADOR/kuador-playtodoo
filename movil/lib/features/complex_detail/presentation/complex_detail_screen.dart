import 'package:material_ui/material_ui.dart';

import '../../../core/design/app_colors.dart';
import '../../../core/design/app_icon.dart';
import '../../../core/design/tokens.g.dart';
import '../../../shared/ui/app_button.dart';
import '../../../shared/ui/app_card.dart';
import '../../../shared/ui/app_notice.dart';
import '../../../shared/ui/app_photo_gallery.dart';
import '../../../shared/ui/app_skeleton.dart';
import '../domain/public_complex.dart';
import '../domain/public_complex_api.dart';
import 'complex_detail_text.dart';

/// Opens the slots of [court] of [complex].
typedef CourtSelected = void Function(
  BuildContext context,
  PublicComplex complex,
  PublicCourt court,
);

/// M3 · detalle del complejo: photos, name, address, price range and the
/// courts with their price, without a session. It lives behind the
/// `TenantGate` of the complex, and [api] only talks to that complex.
class ComplexDetailScreen extends StatefulWidget {
  const ComplexDetailScreen({
    super.key,
    required this.api,
    required this.onBack,
    required this.onFindAnotherComplex,
    required this.onCourtSelected,
    this.onLoadFailed,
  });

  final PublicComplexApi api;

  /// Leaves the complex, back to the search and its position.
  final VoidCallback onBack;

  /// «Buscar otro complejo» when the complex has no courts.
  final VoidCallback onFindAnotherComplex;
  final CourtSelected onCourtSelected;

  /// The detail could not be loaded, for example to check the complex again.
  final VoidCallback? onLoadFailed;

  @override
  State<ComplexDetailScreen> createState() => _ComplexDetailScreenState();
}

enum _LoadStatus { loading, error, ready }

class _ComplexDetailScreenState extends State<ComplexDetailScreen> {
  _LoadStatus _status = _LoadStatus.loading;
  PublicComplex? _complex;

  /// Only the answer of the latest load is applied.
  int _loadGeneration = 0;

  @override
  void initState() {
    super.initState();
    _load();
  }

  Future<void> _load() async {
    final generation = ++_loadGeneration;
    setState(() => _status = _LoadStatus.loading);
    try {
      final complex = await widget.api.getComplex();
      if (!mounted || generation != _loadGeneration) return;
      setState(() {
        _complex = complex;
        _status = _LoadStatus.ready;
      });
    } on PublicComplexProblem {
      _showError(generation);
    } on PublicComplexConnectionFailure {
      _showError(generation);
    }
  }

  void _showError(int generation) {
    if (!mounted || generation != _loadGeneration) return;
    setState(() => _status = _LoadStatus.error);
    widget.onLoadFailed?.call();
  }

  @override
  Widget build(BuildContext context) {
    final complex = _complex;
    return Scaffold(
      appBar: AppBar(leading: BackButton(onPressed: widget.onBack)),
      body: SafeArea(
        child: _ReadableColumn(
          child: switch (_status) {
            _LoadStatus.loading => const _DetailSkeleton(),
            _LoadStatus.error => _DetailError(onRetry: _load),
            _LoadStatus.ready => _DetailContent(
              complex: complex!,
              onFindAnotherComplex: widget.onFindAnotherComplex,
              onCourtSelected: (court) =>
                  widget.onCourtSelected(context, complex, court),
            ),
          },
        ),
      ),
    );
  }
}

/// One centered column on wide screens (tablets, web), so the 16:9 gallery
/// does not grow past the screen height. Full width on a phone.
class _ReadableColumn extends StatelessWidget {
  const _ReadableColumn({required this.child});

  /// Half the web content width.
  static const double _maxWidth = AppTokens.sizeContentMax / 2;

  final Widget child;

  @override
  Widget build(BuildContext context) {
    return Align(
      alignment: Alignment.topCenter,
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: _maxWidth),
        child: child,
      ),
    );
  }
}

class _DetailContent extends StatelessWidget {
  const _DetailContent({
    required this.complex,
    required this.onFindAnotherComplex,
    required this.onCourtSelected,
  });

  final PublicComplex complex;
  final VoidCallback onFindAnotherComplex;
  final ValueChanged<PublicCourt> onCourtSelected;

  @override
  Widget build(BuildContext context) {
    final textTheme = Theme.of(context).textTheme;
    final muted = Theme.of(context).colorScheme.onSurfaceVariant;
    final address = complex.address;
    final zone = zoneAndCity(complex);
    return ListView(
      padding: const EdgeInsets.all(AppTokens.space4),
      children: [
        if (complex.photos.isNotEmpty) ...[
          AppPhotoGallery(
            photoUrls: [for (final photo in complex.photos) photo.url],
            photoLabel: (index, total) =>
                photoLabel(complex.name, index, total),
            previousLabel: ComplexDetailText.previousPhoto,
            nextLabel: ComplexDetailText.nextPhoto,
          ),
          const SizedBox(height: AppTokens.space4),
        ],
        Semantics(
          header: true,
          child: Text(
            complex.name,
            style: textTheme.titleLarge?.copyWith(
              color: context.appColors.brandNavy,
              fontWeight: AppTokens.fontWeightExtrabold,
            ),
          ),
        ),
        if (address != null) ...[
          const SizedBox(height: AppTokens.space2),
          MergeSemantics(
            child: Row(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                AppIcon(
                  AppIcons.mapPin,
                  color: muted,
                  size: AppTokens.fontSizeMd,
                ),
                const SizedBox(width: AppTokens.space1),
                Expanded(
                  child: Text(
                    address,
                    style: textTheme.bodyMedium?.copyWith(color: muted),
                  ),
                ),
              ],
            ),
          ),
        ],
        if (zone != null) ...[
          const SizedBox(height: AppTokens.space1),
          Text(zone, style: textTheme.bodyMedium?.copyWith(color: muted)),
        ],
        const SizedBox(height: AppTokens.space2),
        Text(
          formatComplexPriceRange(complex.courts),
          style: textTheme.labelLarge,
        ),
        const SizedBox(height: AppTokens.space5),
        Semantics(
          header: true,
          child: Text(
            ComplexDetailText.courtsTitle,
            style: textTheme.titleMedium,
          ),
        ),
        const SizedBox(height: AppTokens.space3),
        if (complex.courts.isEmpty)
          AppNotice(
            tone: AppNoticeTone.info,
            message: ComplexDetailText.noCourts,
            action: AppButton(
              label: ComplexDetailText.findAnotherComplex,
              variant: AppButtonVariant.secondary,
              onPressed: onFindAnotherComplex,
            ),
          )
        else
          for (final (index, court) in complex.courts.indexed) ...[
            if (index > 0) const SizedBox(height: AppTokens.space3),
            _CourtCard(court: court, onTap: () => onCourtSelected(court)),
          ],
      ],
    );
  }
}

/// Court card: name, «Ver horarios» and its price per hour. One button.
class _CourtCard extends StatelessWidget {
  const _CourtCard({required this.court, required this.onTap});

  final PublicCourt court;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final textTheme = Theme.of(context).textTheme;
    final scheme = Theme.of(context).colorScheme;
    return AppCard(
      semanticLabel: describeCourtCard(court),
      onTap: onTap,
      child: Row(
        children: [
          Expanded(
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(court.name, style: textTheme.titleMedium),
                const SizedBox(height: AppTokens.space1),
                Text(
                  ComplexDetailText.seeSlots,
                  style: textTheme.bodyMedium?.copyWith(color: scheme.primary),
                ),
              ],
            ),
          ),
          const SizedBox(width: AppTokens.space3),
          Flexible(
            child: Text(
              formatCourtPrice(court),
              textAlign: TextAlign.end,
              style: textTheme.labelLarge,
            ),
          ),
          const SizedBox(width: AppTokens.space2),
          AppIcon(AppIcons.chevronRight, color: scheme.onSurfaceVariant),
        ],
      ),
    );
  }
}

/// Photo, three lines and two court cards, announced once.
class _DetailSkeleton extends StatelessWidget {
  const _DetailSkeleton();

  static const List<double> _headerLineWidthFactors = [0.7, 0.9, 0.4];
  static const int _courtCount = 2;

  @override
  Widget build(BuildContext context) {
    return Semantics(
      label: ComplexDetailText.loading,
      container: true,
      child: ExcludeSemantics(
        child: ListView(
          padding: const EdgeInsets.all(AppTokens.space4),
          children: [
            AspectRatio(
              aspectRatio: AppPhotoGallery.aspectRatio,
              child: DecoratedBox(
                decoration: BoxDecoration(
                  color: context.appColors.surfaceAlt,
                  borderRadius: BorderRadius.circular(AppTokens.radiusLg),
                ),
              ),
            ),
            const SizedBox(height: AppTokens.space4),
            const AppSkeleton(
              label: '',
              lineWidthFactors: _headerLineWidthFactors,
            ),
            for (var i = 0; i < _courtCount; i++) ...[
              const SizedBox(height: AppTokens.space3),
              const AppCard(isLoading: true, child: SizedBox.shrink()),
            ],
          ],
        ),
      ),
    );
  }
}

class _DetailError extends StatelessWidget {
  const _DetailError({required this.onRetry});

  final VoidCallback onRetry;

  @override
  Widget build(BuildContext context) {
    return ListView(
      padding: const EdgeInsets.all(AppTokens.space4),
      children: [
        AppNotice(
          tone: AppNoticeTone.error,
          message: ComplexDetailText.loadFailed,
          action: AppButton(
            label: ComplexDetailText.retry,
            variant: AppButtonVariant.secondary,
            onPressed: onRetry,
          ),
        ),
      ],
    );
  }
}
