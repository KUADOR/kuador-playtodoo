import 'package:material_ui/material_ui.dart';

import '../../core/design/app_colors.dart';
import '../../core/design/app_icon.dart';
import '../../core/design/tokens.g.dart';
import 'app_focus_ring.dart';
import 'app_skeleton.dart';

/// Complex card (Identidad visual v4): a 16:9 photo bleeding at the top and,
/// below it, the name, the address with a location icon and a row with the
/// price and, when known, the distance.
///
/// The whole card is one button read as [semanticLabel]; the photo is
/// decorative. A photo that fails to load shows an image placeholder and the
/// rest of the card keeps working.
class AppComplexCard extends StatelessWidget {
  const AppComplexCard({
    super.key,
    required this.name,
    required this.address,
    required this.priceText,
    required this.photoUrl,
    required this.semanticLabel,
    required this.onTap,
    this.distanceText,
  });

  final String name;
  final String address;
  final String priceText;
  final String? distanceText;
  final String photoUrl;
  final String semanticLabel;
  final VoidCallback onTap;

  static const int _nameMaxLines = 2;

  /// Text scale from which the name may take every line it needs.
  static const double _largeTextScale = 1.3;

  @override
  Widget build(BuildContext context) {
    final textTheme = Theme.of(context).textTheme;
    final colors = context.appColors;
    final muted = Theme.of(context).colorScheme.onSurfaceVariant;
    final isLargeText =
        MediaQuery.textScalerOf(context).scale(AppTokens.fontSizeMd) >=
        AppTokens.fontSizeMd * _largeTextScale;

    return _CardFrame(
      semanticLabel: semanticLabel,
      onTap: onTap,
      child: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          _CoverPhoto(url: photoUrl),
          Padding(
            padding: const EdgeInsets.all(AppTokens.space4),
            child: Column(
              crossAxisAlignment: CrossAxisAlignment.start,
              children: [
                Text(
                  name,
                  maxLines: isLargeText ? null : _nameMaxLines,
                  overflow: isLargeText ? null : TextOverflow.ellipsis,
                  style: textTheme.titleLarge?.copyWith(
                    color: colors.brandNavy,
                    fontWeight: AppTokens.fontWeightExtrabold,
                  ),
                ),
                const SizedBox(height: AppTokens.space2),
                Row(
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
                const SizedBox(height: AppTokens.space2),
                Wrap(
                  alignment: WrapAlignment.spaceBetween,
                  spacing: AppTokens.space3,
                  children: [
                    Text(priceText, style: textTheme.labelLarge),
                    if (distanceText != null)
                      Text(
                        distanceText!,
                        style: textTheme.bodyMedium?.copyWith(color: muted),
                      ),
                  ],
                ),
              ],
            ),
          ),
        ],
      ),
    );
  }
}

/// Loading placeholder with the shape of [AppComplexCard].
class AppComplexCardSkeleton extends StatelessWidget {
  const AppComplexCardSkeleton({super.key, this.label});

  /// What screen readers hear, for example «Buscando complejos cercanos».
  /// Without it the skeleton is silent, for the repeated ones of a list.
  final String? label;

  static const List<double> _lineWidthFactors = [0.7, 0.9, 0.4];

  @override
  Widget build(BuildContext context) {
    return Semantics(
      label: label,
      container: label != null,
      child: ExcludeSemantics(
        child: _CardFrame(
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              AspectRatio(
                aspectRatio: _CoverPhoto.aspectRatio,
                child: ColoredBox(color: context.appColors.surfaceAlt),
              ),
              const Padding(
                padding: EdgeInsets.all(AppTokens.space4),
                child: AppSkeleton(
                  label: '',
                  lineWidthFactors: _lineWidthFactors,
                ),
              ),
            ],
          ),
        ),
      ),
    );
  }
}

/// Surface, large radius, card shadow and border; clips the photo to the
/// rounded corners. With [onTap] the frame is one focusable button.
class _CardFrame extends StatelessWidget {
  const _CardFrame({required this.child, this.onTap, this.semanticLabel});

  final Widget child;
  final VoidCallback? onTap;
  final String? semanticLabel;

  static final BorderRadius _radius = BorderRadius.circular(AppTokens.radiusLg);

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    Widget frame = Material(
      type: MaterialType.transparency,
      child: Ink(
        decoration: BoxDecoration(
          color: scheme.surface,
          borderRadius: _radius,
          border: Border.all(
            color: scheme.outlineVariant,
            width: AppTokens.borderWidthSm,
          ),
          boxShadow: AppTokens.shadowCard,
        ),
        child: InkWell(
          onTap: onTap,
          borderRadius: _radius,
          child: ClipRRect(borderRadius: _radius, child: child),
        ),
      ),
    );
    if (onTap == null) return frame;

    frame = AppFocusRing(borderRadius: _radius, child: frame);
    return Semantics(
      container: true,
      button: true,
      label: semanticLabel,
      child: ExcludeSemantics(child: frame),
    );
  }
}

class _CoverPhoto extends StatelessWidget {
  const _CoverPhoto({required this.url});

  static const double aspectRatio = 16 / 9;

  final String url;

  @override
  Widget build(BuildContext context) {
    final placeholder = ColoredBox(
      color: context.appColors.surfaceAlt,
      child: Center(
        child: AppIcon(
          AppIcons.image,
          color: Theme.of(context).colorScheme.onSurfaceVariant,
          size: AppTokens.space6,
        ),
      ),
    );
    return AspectRatio(
      aspectRatio: aspectRatio,
      child: Image.network(
        url,
        fit: BoxFit.cover,
        excludeFromSemantics: true,
        loadingBuilder: (context, child, progress) =>
            progress == null ? child : placeholder,
        errorBuilder: (context, error, stackTrace) => KeyedSubtree(
          key: const ValueKey('photo-placeholder'),
          child: placeholder,
        ),
      ),
    );
  }
}
