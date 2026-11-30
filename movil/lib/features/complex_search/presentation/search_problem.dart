import 'package:material_ui/material_ui.dart';

import '../../../core/design/tokens.g.dart';
import '../../../shared/ui/app_notice.dart';

/// Empty or failed state of a search: the message and its stacked actions.
class SearchProblem extends StatelessWidget {
  const SearchProblem({
    super.key,
    required this.tone,
    required this.message,
    required this.actions,
  });

  final AppNoticeTone tone;
  final String message;
  final List<Widget> actions;

  @override
  Widget build(BuildContext context) {
    return AppNotice(
      tone: tone,
      message: message,
      action: Column(
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          for (final (index, action) in actions.indexed) ...[
            if (index > 0) const SizedBox(height: AppTokens.space3),
            action,
          ],
        ],
      ),
    );
  }
}
