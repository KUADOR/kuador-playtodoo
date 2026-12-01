import 'package:material_ui/material_ui.dart';

import '../../../core/design/tokens.g.dart';

/// Keeps the search in one centered column on wide screens (tablets, web), so
/// the 16:9 photos of the cards do not grow past the screen height. On a
/// phone it is the full width.
class ReadableWidth extends StatelessWidget {
  const ReadableWidth({super.key, required this.child});

  /// Half the web content width: one card column.
  static const double maxWidth = AppTokens.sizeContentMax / 2;

  final Widget child;

  @override
  Widget build(BuildContext context) {
    return Align(
      alignment: Alignment.topCenter,
      child: ConstrainedBox(
        constraints: const BoxConstraints(maxWidth: maxWidth),
        child: child,
      ),
    );
  }
}
