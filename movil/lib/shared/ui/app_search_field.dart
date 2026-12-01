import 'package:flutter/services.dart';
import 'package:material_ui/material_ui.dart';

import '../../core/design/app_colors.dart';
import '../../core/design/app_icon.dart';
import '../../core/design/tokens.g.dart';
import 'app_button.dart';
import 'app_focus_ring.dart';

/// What the suggestion panel of [AppSearchField] shows.
enum AppSuggestionsStatus { hidden, loading, loaded, failed }

/// Search field with autocomplete (Identidad visual v4): a field with a
/// search icon and a «✕» button while it has text, and below it a panel of
/// suggestions.
///
/// Combobox keyboard: the arrows move the active suggestion, Enter (or the
/// search key) picks it, and Escape closes the panel. The panel states never
/// block the field: the text stays editable while suggestions load or fail.
class AppSearchField<T> extends StatefulWidget {
  const AppSearchField({
    super.key,
    required this.label,
    required this.controller,
    required this.focusNode,
    required this.clearLabel,
    required this.status,
    required this.suggestions,
    required this.suggestionLabel,
    required this.onChanged,
    required this.onSuggestionSelected,
    required this.onCleared,
    required this.onDismissed,
    required this.loadingText,
    required this.emptyText,
    required this.failedText,
    this.helperText,
    this.autofocus = false,
  });

  final String label;
  final String? helperText;
  final TextEditingController controller;
  final FocusNode focusNode;
  final bool autofocus;

  /// Accessible name of the «✕» button.
  final String clearLabel;

  final AppSuggestionsStatus status;
  final List<T> suggestions;
  final String Function(T) suggestionLabel;

  final ValueChanged<String> onChanged;
  final ValueChanged<T> onSuggestionSelected;
  final VoidCallback onCleared;

  /// Escape: the caller hides the panel.
  final VoidCallback onDismissed;

  final String loadingText;
  final String emptyText;
  final String failedText;

  @override
  State<AppSearchField<T>> createState() => _AppSearchFieldState<T>();
}

class _AppSearchFieldState<T> extends State<AppSearchField<T>> {
  static const int _noActive = -1;

  int _activeIndex = _noActive;

  bool get _hasSuggestions =>
      widget.status == AppSuggestionsStatus.loaded &&
      widget.suggestions.isNotEmpty;

  @override
  void didUpdateWidget(covariant AppSearchField<T> oldWidget) {
    super.didUpdateWidget(oldWidget);
    if (oldWidget.suggestions != widget.suggestions ||
        oldWidget.status != widget.status) {
      _activeIndex = _noActive;
    }
  }

  KeyEventResult _onKey(FocusNode node, KeyEvent event) {
    if (event is! KeyDownEvent && event is! KeyRepeatEvent) {
      return KeyEventResult.ignored;
    }
    final key = event.logicalKey;
    if (key == LogicalKeyboardKey.escape &&
        widget.status != AppSuggestionsStatus.hidden) {
      widget.onDismissed();
      return KeyEventResult.handled;
    }
    if (!_hasSuggestions) return KeyEventResult.ignored;
    final count = widget.suggestions.length;
    if (key == LogicalKeyboardKey.arrowDown) {
      setState(() => _activeIndex = (_activeIndex + 1) % count);
      return KeyEventResult.handled;
    }
    if (key == LogicalKeyboardKey.arrowUp) {
      setState(
        () => _activeIndex = _activeIndex <= 0 ? count - 1 : _activeIndex - 1,
      );
      return KeyEventResult.handled;
    }
    return KeyEventResult.ignored;
  }

  /// Enter or the search key: the active suggestion, else the first one.
  /// Free text is never searched, so without suggestions nothing happens.
  void _onSubmitted(String _) {
    if (!_hasSuggestions) return;
    final index = _activeIndex == _noActive ? 0 : _activeIndex;
    widget.onSuggestionSelected(widget.suggestions[index]);
  }

  @override
  Widget build(BuildContext context) {
    final theme = Theme.of(context);
    final muted = theme.colorScheme.onSurfaceVariant;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.stretch,
      mainAxisSize: MainAxisSize.min,
      children: [
        ExcludeSemantics(
          child: Text(widget.label, style: theme.textTheme.labelLarge),
        ),
        const SizedBox(height: AppTokens.space1),
        Focus(
          canRequestFocus: false,
          skipTraversal: true,
          onKeyEvent: _onKey,
          child: AppFocusRing(
            borderRadius: BorderRadius.circular(AppTokens.radiusMd),
            child: Semantics(
              label: widget.label,
              hint: widget.helperText,
              child: TextField(
                controller: widget.controller,
                focusNode: widget.focusNode,
                autofocus: widget.autofocus,
                textInputAction: TextInputAction.search,
                onChanged: widget.onChanged,
                onSubmitted: _onSubmitted,
                decoration: InputDecoration(
                  prefixIcon: AppIcon(AppIcons.search, color: muted),
                  suffixIcon: _ClearButton(
                    controller: widget.controller,
                    label: widget.clearLabel,
                    onCleared: widget.onCleared,
                  ),
                  helper: widget.helperText == null
                      ? null
                      : ExcludeSemantics(
                          child: Text(
                            widget.helperText!,
                            style: theme.inputDecorationTheme.helperStyle,
                          ),
                        ),
                ),
              ),
            ),
          ),
        ),
        if (widget.status != AppSuggestionsStatus.hidden) ...[
          const SizedBox(height: AppTokens.space1),
          _SuggestionPanel<T>(
            status: widget.status,
            suggestions: widget.suggestions,
            suggestionLabel: widget.suggestionLabel,
            activeIndex: _activeIndex,
            onSelected: widget.onSuggestionSelected,
            loadingText: widget.loadingText,
            emptyText: widget.emptyText,
            failedText: widget.failedText,
          ),
        ],
      ],
    );
  }
}

class _ClearButton extends StatelessWidget {
  const _ClearButton({
    required this.controller,
    required this.label,
    required this.onCleared,
  });

  final TextEditingController controller;
  final String label;
  final VoidCallback onCleared;

  @override
  Widget build(BuildContext context) {
    return ValueListenableBuilder<TextEditingValue>(
      valueListenable: controller,
      builder: (context, value, _) {
        if (value.text.isEmpty) return const SizedBox.shrink();
        return IconButton(
          tooltip: label,
          constraints: const BoxConstraints.tightFor(
            width: AppTokens.sizeTouchMin,
            height: AppTokens.sizeTouchMin,
          ),
          onPressed: onCleared,
          icon: AppIcon(
            AppIcons.close,
            color: Theme.of(context).colorScheme.onSurfaceVariant,
          ),
        );
      },
    );
  }
}

class _SuggestionPanel<T> extends StatelessWidget {
  const _SuggestionPanel({
    required this.status,
    required this.suggestions,
    required this.suggestionLabel,
    required this.activeIndex,
    required this.onSelected,
    required this.loadingText,
    required this.emptyText,
    required this.failedText,
  });

  final AppSuggestionsStatus status;
  final List<T> suggestions;
  final String Function(T) suggestionLabel;
  final int activeIndex;
  final ValueChanged<T> onSelected;
  final String loadingText;
  final String emptyText;
  final String failedText;

  static const double _indicatorSize = AppTokens.fontSizeMd;

  @override
  Widget build(BuildContext context) {
    final textTheme = Theme.of(context).textTheme;
    final muted = Theme.of(context).colorScheme.onSurfaceVariant;
    Widget message(String text) => Padding(
      padding: const EdgeInsets.all(AppTokens.space3),
      child: Text(text, style: textTheme.bodyMedium?.copyWith(color: muted)),
    );

    final content = switch (status) {
      AppSuggestionsStatus.hidden => const SizedBox.shrink(),
      AppSuggestionsStatus.loading => Padding(
        padding: const EdgeInsets.all(AppTokens.space3),
        child: Row(
          children: [
            SizedBox.square(
              dimension: _indicatorSize,
              child: CircularProgressIndicator(
                strokeWidth: AppTokens.borderWidthLg,
                value: MediaQuery.disableAnimationsOf(context)
                    ? AppButton.reducedMotionSpinnerValue
                    : null,
              ),
            ),
            const SizedBox(width: AppTokens.space2),
            Expanded(child: Text(loadingText, style: textTheme.bodyMedium)),
          ],
        ),
      ),
      AppSuggestionsStatus.failed => message(failedText),
      AppSuggestionsStatus.loaded when suggestions.isEmpty => message(
        emptyText,
      ),
      AppSuggestionsStatus.loaded => Column(
        mainAxisSize: MainAxisSize.min,
        crossAxisAlignment: CrossAxisAlignment.stretch,
        children: [
          for (final (index, suggestion) in suggestions.indexed)
            _SuggestionRow(
              label: suggestionLabel(suggestion),
              isActive: index == activeIndex,
              onTap: () => onSelected(suggestion),
            ),
        ],
      ),
    };

    return Semantics(
      liveRegion: status != AppSuggestionsStatus.loaded,
      container: true,
      child: Container(
        decoration: BoxDecoration(
          color: Theme.of(context).colorScheme.surface,
          borderRadius: BorderRadius.circular(AppTokens.radiusMd),
          boxShadow: AppTokens.shadowOverlay,
        ),
        clipBehavior: Clip.antiAlias,
        child: content,
      ),
    );
  }
}

class _SuggestionRow extends StatelessWidget {
  const _SuggestionRow({
    required this.label,
    required this.isActive,
    required this.onTap,
  });

  final String label;
  final bool isActive;
  final VoidCallback onTap;

  @override
  Widget build(BuildContext context) {
    final muted = Theme.of(context).colorScheme.onSurfaceVariant;
    return Semantics(
      button: true,
      selected: isActive,
      child: Material(
        color: isActive
            ? context.appColors.primaryTint
            : Theme.of(context).colorScheme.surface,
        child: InkWell(
          onTap: onTap,
          // The field keeps the focus: arrows move the active row instead.
          canRequestFocus: false,
          child: ConstrainedBox(
            constraints: const BoxConstraints(
              minHeight: AppTokens.sizeTouchMin,
            ),
            child: Padding(
              padding: const EdgeInsets.symmetric(
                horizontal: AppTokens.space3,
                vertical: AppTokens.space2,
              ),
              child: Row(
                children: [
                  AppIcon(AppIcons.mapPin, color: muted),
                  const SizedBox(width: AppTokens.space2),
                  Expanded(
                    child: Text(
                      label,
                      style: Theme.of(context).textTheme.bodyMedium,
                    ),
                  ),
                ],
              ),
            ),
          ),
        ),
      ),
    );
  }
}
