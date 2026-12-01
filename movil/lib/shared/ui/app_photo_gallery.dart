import 'package:flutter/semantics.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/design/app_colors.dart';
import '../../core/design/app_icon.dart';
import '../../core/design/tokens.g.dart';
import 'app_focus_ring.dart';

/// Read-only photo gallery (Identidad visual v4): a 16:9 photo that slides,
/// «Foto anterior» and «Foto siguiente» buttons and a «1/3» counter on solid
/// backgrounds. It never advances by itself. With one photo there are no
/// controls nor counter.
///
/// Each photo is announced with [photoLabel]; the new one is announced when
/// the buttons change it. A photo that fails to load shows a placeholder.
class AppPhotoGallery extends StatefulWidget {
  const AppPhotoGallery({
    super.key,
    required this.photoUrls,
    required this.photoLabel,
    required this.previousLabel,
    required this.nextLabel,
  }) : assert(photoUrls.length > 0, 'A gallery needs at least one photo');

  final List<String> photoUrls;

  /// «Foto 2 de 3 de Canchas El Sol» for the zero-based [index].
  final String Function(int index, int total) photoLabel;
  final String previousLabel;
  final String nextLabel;

  static const double aspectRatio = 16 / 9;

  @override
  State<AppPhotoGallery> createState() => _AppPhotoGalleryState();
}

class _AppPhotoGalleryState extends State<AppPhotoGallery> {
  static const Duration _slideDuration = Duration(milliseconds: 250);

  final PageController _controller = PageController();
  int _index = 0;

  int get _total => widget.photoUrls.length;

  @override
  void dispose() {
    _controller.dispose();
    super.dispose();
  }

  void _onPageChanged(int index) => setState(() => _index = index);

  Future<void> _goTo(int index) async {
    if (MediaQuery.disableAnimationsOf(context)) {
      _controller.jumpToPage(index);
    } else {
      await _controller.animateToPage(
        index,
        duration: _slideDuration,
        curve: Curves.easeOut,
      );
    }
    if (!mounted) return;
    SemanticsService.sendAnnouncement(
      View.of(context),
      widget.photoLabel(index, _total),
      Directionality.of(context),
    );
  }

  @override
  Widget build(BuildContext context) {
    final hasControls = _total > 1;
    return AspectRatio(
      aspectRatio: AppPhotoGallery.aspectRatio,
      child: ClipRRect(
        borderRadius: BorderRadius.circular(AppTokens.radiusLg),
        child: Stack(
          fit: StackFit.expand,
          children: [
            PageView.builder(
              controller: _controller,
              itemCount: _total,
              onPageChanged: _onPageChanged,
              itemBuilder: (context, index) => Semantics(
                image: true,
                label: widget.photoLabel(index, _total),
                child: _GalleryPhoto(url: widget.photoUrls[index]),
              ),
            ),
            if (hasControls) ...[
              Align(
                alignment: Alignment.centerLeft,
                child: _GalleryButton(
                  icon: AppIcons.chevronLeft,
                  label: widget.previousLabel,
                  onPressed: _index > 0 ? () => _goTo(_index - 1) : null,
                ),
              ),
              Align(
                alignment: Alignment.centerRight,
                child: _GalleryButton(
                  icon: AppIcons.chevronRight,
                  label: widget.nextLabel,
                  onPressed: _index < _total - 1
                      ? () => _goTo(_index + 1)
                      : null,
                ),
              ),
              Align(
                alignment: Alignment.bottomRight,
                child: _Counter(text: '${_index + 1}/$_total'),
              ),
            ],
          ],
        ),
      ),
    );
  }
}

/// 44 × 44 button on a solid surface with an `fg-muted` border. Disabled at
/// the ends of the gallery.
class _GalleryButton extends StatelessWidget {
  const _GalleryButton({
    required this.icon,
    required this.label,
    required this.onPressed,
  });

  final AppIcons icon;
  final String label;
  final VoidCallback? onPressed;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final colors = context.appColors;
    final isEnabled = onPressed != null;
    final shape = RoundedRectangleBorder(
      borderRadius: BorderRadius.circular(AppTokens.radiusMd),
      side: BorderSide(
        color: isEnabled ? scheme.onSurfaceVariant : colors.disabledBorder,
        width: AppTokens.borderWidthSm,
      ),
    );
    return Padding(
      padding: const EdgeInsets.all(AppTokens.space2),
      child: AppFocusRing(
        borderRadius: BorderRadius.circular(AppTokens.radiusMd),
        child: Semantics(
          button: true,
          enabled: isEnabled,
          label: label,
          excludeSemantics: true,
          child: Material(
            color: scheme.surface,
            shape: shape,
            child: InkWell(
              customBorder: shape,
              onTap: onPressed,
              child: SizedBox.square(
                dimension: AppTokens.sizeTouchMin,
                child: Center(
                  child: AppIcon(
                    icon,
                    color: isEnabled
                        ? scheme.onSurface
                        : colors.disabledForeground,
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

/// «1/3» on a solid surface. Screen readers already hear the position in the
/// label of the photo.
class _Counter extends StatelessWidget {
  const _Counter({required this.text});

  final String text;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    return Padding(
      padding: const EdgeInsets.all(AppTokens.space2),
      child: ExcludeSemantics(
        child: DecoratedBox(
          decoration: BoxDecoration(
            color: scheme.surface,
            borderRadius: BorderRadius.circular(AppTokens.radiusPill),
          ),
          child: Padding(
            padding: const EdgeInsets.symmetric(
              horizontal: AppTokens.space3,
              vertical: AppTokens.space1,
            ),
            child: Text(text, style: Theme.of(context).textTheme.labelMedium),
          ),
        ),
      ),
    );
  }
}

class _GalleryPhoto extends StatelessWidget {
  const _GalleryPhoto({required this.url});

  static const Key placeholderKey = ValueKey('gallery-photo-placeholder');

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
    return Image.network(
      url,
      fit: BoxFit.cover,
      excludeFromSemantics: true,
      loadingBuilder: (context, child, progress) =>
          progress == null ? child : placeholder,
      errorBuilder: (context, error, stackTrace) =>
          KeyedSubtree(key: placeholderKey, child: placeholder),
    );
  }
}
