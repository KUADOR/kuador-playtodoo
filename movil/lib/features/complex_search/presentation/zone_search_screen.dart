import 'dart:async';

import 'package:flutter/semantics.dart';
import 'package:material_ui/material_ui.dart';

import '../../../core/design/app_icon.dart';
import '../../../core/design/tokens.g.dart';
import '../../../shared/ui/app_button.dart';
import '../../../shared/ui/app_notice.dart';
import '../../../shared/ui/app_search_field.dart';
import '../domain/complex_search_api.dart';
import '../domain/player_location.dart';
import '../domain/zone_suggestions_api.dart';
import 'complex_pager.dart';
import 'complex_results_view.dart';
import 'complex_search_text.dart';
import 'readable_width.dart';
import 'search_problem.dart';

/// How the player leaves M2, besides going back.
enum ZoneSearchOutcome { useMyLocation }

/// M2 · Buscar por ciudad o zona: the player types, picks a zone of the
/// location catalog and sees its visible complexes. It needs neither the
/// location permission nor a session.
class ZoneSearchScreen extends StatefulWidget {
  const ZoneSearchScreen({
    super.key,
    required this.searchApi,
    required this.suggestionsApi,
    required this.location,
    required this.onComplexSelected,
    this.pageSize = ComplexSearchApi.defaultPageSize,
    this.typingDelay = defaultTypingDelay,
  });

  /// Pause in the typing before suggestions are asked for.
  static const Duration defaultTypingDelay = Duration(milliseconds: 300);

  final ComplexSearchApi searchApi;
  final ZoneSuggestionsApi suggestionsApi;
  final PlayerLocation location;
  final ComplexSelected onComplexSelected;
  final int pageSize;
  final Duration typingDelay;

  @override
  State<ZoneSearchScreen> createState() => _ZoneSearchScreenState();
}

class _ZoneSearchScreenState extends State<ZoneSearchScreen> {
  final TextEditingController _text = TextEditingController();
  final FocusNode _field = FocusNode();
  final ComplexPager _pager = ComplexPager();

  Timer? _typing;
  int _suggestionRequest = 0;
  AppSuggestionsStatus _suggestionsStatus = AppSuggestionsStatus.hidden;
  List<ZoneSuggestion> _suggestions = const [];
  ZoneSuggestion? _zone;
  bool _permissionBlocked = false;

  @override
  void initState() {
    super.initState();
    _pager.addListener(_onPagerChanged);
  }

  @override
  void dispose() {
    _typing?.cancel();
    _pager
      ..removeListener(_onPagerChanged)
      ..dispose();
    _text.dispose();
    _field.dispose();
    super.dispose();
  }

  void _onPagerChanged() => setState(() {});

  void _onTextChanged(String text) {
    _typing?.cancel();
    if (_zone != null && text != _zone!.label) {
      _zone = null;
      _pager.reset();
    }
    if (text.trim().length < ZoneSuggestionsApi.minTextLength) {
      _hideSuggestions();
      return;
    }
    _typing = Timer(widget.typingDelay, () => _loadSuggestions(text));
  }

  Future<void> _loadSuggestions(String text) async {
    final request = ++_suggestionRequest;
    setState(() => _suggestionsStatus = AppSuggestionsStatus.loading);
    try {
      final suggestions = await widget.suggestionsApi.suggestZones(text);
      if (!mounted || request != _suggestionRequest) return;
      setState(() {
        _suggestions = suggestions;
        _suggestionsStatus = AppSuggestionsStatus.loaded;
      });
      _announce(
        suggestions.isEmpty
            ? ComplexSearchText.noSuggestions
            : suggestionCount(suggestions.length),
      );
    } on ZoneSuggestionsFailure {
      if (!mounted || request != _suggestionRequest) return;
      setState(() => _suggestionsStatus = AppSuggestionsStatus.failed);
    }
  }

  void _hideSuggestions() {
    _typing?.cancel();
    // A suggestion answer still on its way must not open the panel again.
    _suggestionRequest++;
    setState(() {
      _suggestionsStatus = AppSuggestionsStatus.hidden;
      _suggestions = const [];
    });
  }

  void _selectZone(ZoneSuggestion zone) {
    _text.value = TextEditingValue(
      text: zone.label,
      selection: TextSelection.collapsed(offset: zone.label.length),
    );
    _hideSuggestions();
    _field.unfocus();
    _zone = zone;
    _pager.load(
      (page) => widget.searchApi.listByZone(
        zoneId: zone.zoneId,
        page: page,
        size: widget.pageSize,
      ),
    );
  }

  void _clear() {
    _text.clear();
    _zone = null;
    _pager.reset();
    _hideSuggestions();
    _field.requestFocus();
  }

  /// «Cambiar zona»: focus on the field with its text selected.
  void _changeZone() {
    _text.selection = TextSelection(
      baseOffset: 0,
      extentOffset: _text.text.length,
    );
    _field.requestFocus();
  }

  Future<void> _useMyLocation() async {
    final status = await widget.location.checkPermission();
    if (!mounted) return;
    if (status == LocationPermissionStatus.blocked) {
      setState(() => _permissionBlocked = true);
      return;
    }
    Navigator.of(context).pop(ZoneSearchOutcome.useMyLocation);
  }

  void _announce(String message) {
    SemanticsService.sendAnnouncement(
      View.of(context),
      message,
      Directionality.of(context),
    );
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text(ComplexSearchText.zoneSearchTitle)),
      body: SafeArea(
        child: ReadableWidth(
          child: ComplexResultsView(
            pager: _pager,
            header: _header(context),
            loadingLabel: ComplexSearchText.loadingZoneResults,
            emptyView: SearchProblem(
              tone: AppNoticeTone.warning,
              message: zoneEmpty(_zone?.label ?? ''),
              actions: [
                AppButton(
                  label: ComplexSearchText.changeZone,
                  variant: AppButtonVariant.secondary,
                  onPressed: _changeZone,
                ),
              ],
            ),
            failureView: _failureView,
            onSelected: (complex) => widget.onComplexSelected(context, complex),
          ),
        ),
      ),
    );
  }

  List<Widget> _header(BuildContext context) {
    final zone = _zone;
    final showTitle =
        zone != null &&
        _pager.status == PagerStatus.loaded &&
        _pager.complexes.isNotEmpty;
    return [
      AppSearchField<ZoneSuggestion>(
        label: ComplexSearchText.zoneFieldLabel,
        helperText: ComplexSearchText.zoneFieldHelp,
        controller: _text,
        focusNode: _field,
        autofocus: true,
        clearLabel: ComplexSearchText.clearText,
        status: _suggestionsStatus,
        suggestions: _suggestions,
        suggestionLabel: (zone) => zone.label,
        onChanged: _onTextChanged,
        onSuggestionSelected: _selectZone,
        onCleared: _clear,
        onDismissed: _hideSuggestions,
        loadingText: ComplexSearchText.searchingSuggestions,
        emptyText: ComplexSearchText.noSuggestions,
        failedText: ComplexSearchText.suggestionsFailed,
      ),
      const SizedBox(height: AppTokens.space3),
      Align(
        alignment: AlignmentDirectional.centerStart,
        child: AppButton(
          label: ComplexSearchText.useMyLocation,
          variant: AppButtonVariant.text,
          leadingIcon: AppIcons.locate,
          onPressed: _useMyLocation,
        ),
      ),
      if (_permissionBlocked) ...[
        const SizedBox(height: AppTokens.space3),
        AppNotice(
          tone: AppNoticeTone.warning,
          message: ComplexSearchText.permissionBlocked,
          action: AppButton(
            label: ComplexSearchText.openSettings,
            variant: AppButtonVariant.secondary,
            onPressed: widget.location.openAppSettings,
          ),
        ),
      ],
      if (showTitle) ...[
        const SizedBox(height: AppTokens.space4),
        Semantics(
          header: true,
          child: Text(
            zoneResultsTitle(zone.label),
            style: Theme.of(context).textTheme.titleLarge,
          ),
        ),
      ],
    ];
  }

  Widget _failureView(Object? failure) => switch (failure) {
    ZoneNotFound() => SearchProblem(
      tone: AppNoticeTone.warning,
      message: ComplexSearchText.zoneNotFound,
      actions: [
        AppButton(
          label: ComplexSearchText.changeZone,
          variant: AppButtonVariant.secondary,
          onPressed: _changeZone,
        ),
      ],
    ),
    _ => SearchProblem(
      tone: AppNoticeTone.error,
      message: ComplexSearchText.zoneFailed,
      actions: [
        AppButton(label: ComplexSearchText.retry, onPressed: _pager.reload),
      ],
    ),
  };
}
