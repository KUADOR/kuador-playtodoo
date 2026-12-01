import 'package:material_ui/material_ui.dart';

import '../../../core/design/tokens.g.dart';
import '../../../shared/ui/app_button.dart';
import '../../../shared/ui/app_notice.dart';
import '../../../shared/ui/booking_calendar/booking_calendar.dart';
import '../../../shared/ui/booking_calendar/calendar_dates.dart';
import '../../../shared/ui/booking_calendar/calendar_text.dart';
import '../../player_account/presentation/account_access.dart';
import '../../player_account/presentation/account_required_sheet.dart';
import '../domain/bookable_court.dart';
import '../domain/booking_failures.dart';
import '../domain/bookings_api.dart';
import '../domain/player_booking.dart';
import 'booking_summary.dart';
import 'booking_text.dart';
import 'court_calendar_days.dart';
import 'court_schedule.dart';
import 'pending_booking_screen.dart';

/// Pantalla 1 and M4 · horarios de una cancha: the player picks a free slot
/// and holds it as a pending booking. Handles the conflict notice (Pantalla
/// 2) and the warning for a second booking at the same time (Pantalla 5),
/// then opens the countdown (Pantalla 3).
///
/// With [accountAccess], a player without a session can see the slots and
/// is asked for an account (M5) when booking; nothing is created or held.
/// The slots are loaded again on entering, on changing the date or view, on
/// coming back to the foreground, after the account sheet and after a
/// conflict. A selection that became occupied is cleared with a notice.
class CourtBookingScreen extends StatefulWidget {
  const CourtBookingScreen({
    super.key,
    required this.api,
    required this.schedule,
    required this.courtId,
    required this.courtName,
    required this.slotMinutes,
    required this.today,
    required this.now,
    this.complexName,
    this.accountAccess,
    this.onLoadFailed,
  });

  /// Creates the booking once the player has a session.
  final BookingsApi api;
  final CourtSchedule schedule;
  final String courtId;
  final String courtName;

  /// Slot length shown until the first load tells the real one.
  final int slotMinutes;

  /// Current local date of the complex.
  final IsoDate today;

  /// Device clock, injected so the countdown can be tested.
  final DateTime Function() now;

  /// Shown under the court name.
  final String? complexName;

  /// Null when the player is known to be signed in.
  final AccountAccess? accountAccess;

  /// The slots could not be loaded, for example to check the complex again.
  final VoidCallback? onLoadFailed;

  @override
  State<CourtBookingScreen> createState() => _CourtBookingScreenState();
}

class _CourtBookingScreenState extends State<CourtBookingScreen> {
  late final AppLifecycleListener _lifecycle;
  late DateRange _range = DateRange(from: widget.today, to: widget.today);

  /// Date the calendar shows when it is rebuilt by «Ver el día siguiente».
  late IsoDate _calendarDate = widget.today;
  CalendarStatus _calendarStatus = CalendarStatus.loading;
  List<CalendarDay> _days = const [];
  late int _slotMinutes = widget.slotMinutes;
  ComplexTimeZone? _timeZone;
  SlotSelection? _selection;
  bool _selectionWasTaken = false;
  bool _isSubmitting = false;
  String? _reserveError;

  /// Only the answer of the latest load is applied.
  int _loadGeneration = 0;

  @override
  void initState() {
    super.initState();
    _lifecycle = AppLifecycleListener(onResume: _loadSlots);
    _loadSlots();
  }

  @override
  void dispose() {
    _lifecycle.dispose();
    super.dispose();
  }

  Future<void> _loadSlots() async {
    final generation = ++_loadGeneration;
    final range = _range;
    setState(() => _calendarStatus = CalendarStatus.loading);
    try {
      final loaded = await widget.schedule.loadDays(range);
      if (!mounted || generation != _loadGeneration) return;
      setState(() => _apply(range, loaded));
    } on CourtScheduleFailure {
      if (!mounted || generation != _loadGeneration) return;
      setState(() => _calendarStatus = CalendarStatus.error);
      widget.onLoadFailed?.call();
    }
  }

  void _apply(DateRange range, CourtDays loaded) {
    _days = loaded.days;
    _slotMinutes = loaded.slotMinutes;
    _timeZone = loaded.timeZone;
    _calendarStatus = CalendarStatus.ready;
    final selection = _selection;
    if (selection != null &&
        _isWithin(selection.date, range) &&
        !_isFree(selection)) {
      _selection = null;
      _selectionWasTaken = true;
    }
  }

  bool _isFree(SlotSelection selection) => _days.any(
    (day) =>
        day.date == selection.date &&
        day.slots.any(
          (slot) =>
              slot.start == selection.start &&
              slot.availability == SlotAvailability.available,
        ),
  );

  void _changeRange(DateRange range) {
    _range = range;
    _loadSlots();
  }

  void _showNextDay() {
    final next = addDays(_range.from, 1);
    setState(() => _calendarDate = next);
    _changeRange(DateRange(from: next, to: next));
  }

  void _select(SlotSelection? selection) {
    setState(() {
      _selection = selection;
      _selectionWasTaken = false;
      _reserveError = null;
    });
  }

  Future<void> _onReserve() async {
    final access = widget.accountAccess;
    if (access != null && !access.session.isSignedIn) {
      await _askForAccount(access);
      return;
    }
    await _reserve();
  }

  /// M5: nothing is booked. Whatever the player does, the slots are checked
  /// again on coming back, keeping the selection while it is still free.
  Future<void> _askForAccount(AccountAccess access) async {
    final selectionText = _selectionText();
    if (selectionText == null) return;
    final action = await showAccountRequiredSheet(
      context,
      selectionText: selectionText,
    );
    if (!mounted) return;
    if (action != null) {
      await access.openAccount(context, action);
      if (!mounted) return;
    }
    _loadSlots();
  }

  Future<void> _reserve({bool acknowledgeOwnOverlap = false}) async {
    final selection = _selection;
    final timeZone = _timeZone;
    if (selection == null || timeZone == null) return;
    setState(() {
      _isSubmitting = true;
      _reserveError = null;
    });
    try {
      final booking = await widget.api.createPendingBooking(
        courtId: widget.courtId,
        start: selectionStartUtc(selection, timeZone),
        acknowledgeOwnOverlap: acknowledgeOwnOverlap,
      );
      final receivedAt = widget.now();
      if (!mounted) return;
      setState(() => _isSubmitting = false);
      await _openPendingBooking(booking, receivedAt, timeZone);
    } on OwnOverlapProblem catch (problem) {
      _stopSubmitting();
      await _askToBookAgain(problem.existingBooking, timeZone);
    } on BookingProblem catch (problem) {
      _stopSubmitting();
      if (problem.code == BookingProblemCode.slotUnavailable) {
        await _showSlotUnavailable();
      } else {
        _showReserveError(BookingText.reserveRejected);
      }
    } on BookingConnectionFailure {
      _stopSubmitting();
      _showReserveError(BookingText.reserveFailed);
    }
  }

  void _stopSubmitting() {
    if (mounted) setState(() => _isSubmitting = false);
  }

  void _showReserveError(String message) {
    if (mounted) setState(() => _reserveError = message);
  }

  /// The slot was taken first: the stale selection is cleared and the
  /// availability refreshed while the notice is open.
  Future<void> _showSlotUnavailable() async {
    if (!mounted) return;
    setState(() => _selection = null);
    _loadSlots();
    await showAppNoticeSheet<void>(
      context: context,
      tone: AppNoticeTone.error,
      title: BookingText.slotUnavailableTitle,
      message: BookingText.slotUnavailable,
      actions: const [
        AppNoticeAction(label: BookingText.chooseAnotherSlot, value: null),
      ],
    );
  }

  Future<void> _askToBookAgain(
    PlayerBooking existingBooking,
    ComplexTimeZone timeZone,
  ) async {
    if (!mounted) return;
    final shouldContinue = await showAppNoticeSheet<bool>(
      context: context,
      tone: AppNoticeTone.warning,
      title: BookingText.ownOverlapTitle,
      message: BookingText.ownOverlapBody,
      details: BookingSummary(
        start: existingBooking.start,
        end: existingBooking.end,
        timeZone: timeZone,
      ),
      actions: const [
        AppNoticeAction(label: BookingText.continueBooking, value: true),
        AppNoticeAction(
          label: BookingText.goBack,
          value: false,
          variant: AppButtonVariant.secondary,
        ),
      ],
    );
    if (shouldContinue ?? false) {
      await _reserve(acknowledgeOwnOverlap: true);
    }
  }

  Future<void> _openPendingBooking(
    PlayerBooking booking,
    DateTime receivedAt,
    ComplexTimeZone timeZone,
  ) async {
    await Navigator.of(context).push(
      MaterialPageRoute<void>(
        builder: (_) => PendingBookingScreen(
          api: widget.api,
          booking: booking,
          courtName: widget.courtName,
          timeZone: timeZone,
          receivedAt: receivedAt,
          now: widget.now,
        ),
      ),
    );
    if (!mounted) return;
    setState(() => _selection = null);
    _loadSlots();
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(
        title: _ScreenTitle(
          courtName: widget.courtName,
          complexName: widget.complexName,
        ),
      ),
      body: SafeArea(
        child: SingleChildScrollView(
          padding: const EdgeInsets.all(AppTokens.space4),
          child: Column(
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              BookingCalendar(
                key: ValueKey(_calendarDate),
                slotDurationMinutes: _slotMinutes,
                days: _days,
                today: widget.today,
                initialDate: _calendarDate,
                selected: _selection,
                status: _calendarStatus,
                onSelectionChange: _isSubmitting ? null : _select,
                onRangeChange: _changeRange,
                onRetry: _loadSlots,
              ),
              if (_hasNoFreeSlotLeft) ...[
                const SizedBox(height: AppTokens.space4),
                AppNotice(
                  tone: AppNoticeTone.info,
                  message: BookingText.noFreeSlotsLeft,
                  action: AppButton(
                    label: BookingText.seeNextDay,
                    variant: AppButtonVariant.secondary,
                    onPressed: _showNextDay,
                  ),
                ),
              ],
              if (_selectionWasTaken) ...[
                const SizedBox(height: AppTokens.space4),
                const AppNotice(
                  tone: AppNoticeTone.warning,
                  message: BookingText.slotTakenOnRefresh,
                ),
              ],
              if (_reserveError != null) ...[
                const SizedBox(height: AppTokens.space4),
                AppNotice(tone: AppNoticeTone.error, message: _reserveError!),
              ],
            ],
          ),
        ),
      ),
      bottomNavigationBar: _ReserveFooter(
        selectionText: _selectionText(),
        isSubmitting: _isSubmitting,
        onReserve: _canReserve ? _onReserve : null,
      ),
    );
  }

  bool get _canReserve =>
      _selection != null && _calendarStatus == CalendarStatus.ready;

  /// The day view shows a day with slots and every one is occupied.
  bool get _hasNoFreeSlotLeft {
    if (_calendarStatus != CalendarStatus.ready || _range.from != _range.to) {
      return false;
    }
    final slots = [
      for (final day in _days)
        if (day.date == _range.from) ...day.slots,
    ];
    return slots.isNotEmpty &&
        slots.every((slot) => slot.availability == SlotAvailability.occupied);
  }

  /// `Cancha 1 · viernes 4 de diciembre de 2026 · 20:00–21:00`.
  String? _selectionText() {
    final selection = _selection;
    if (selection == null) return null;
    final end = addMinutes(selection.start, _slotMinutes);
    return '${widget.courtName} · ${formatLongDate(selection.date)} · '
        '${formatSlotLabel(selection.start, end)}';
  }
}

bool _isWithin(IsoDate date, DateRange range) =>
    date.compareTo(range.from) >= 0 && date.compareTo(range.to) <= 0;

/// Court name and, below, the name of the complex.
class _ScreenTitle extends StatelessWidget {
  const _ScreenTitle({required this.courtName, required this.complexName});

  final String courtName;
  final String? complexName;

  @override
  Widget build(BuildContext context) {
    final complexName = this.complexName;
    if (complexName == null) return Text(courtName);
    final textTheme = Theme.of(context).textTheme;
    return Column(
      crossAxisAlignment: CrossAxisAlignment.start,
      children: [
        Text(courtName),
        Text(
          complexName,
          style: textTheme.bodySmall?.copyWith(
            color: Theme.of(context).colorScheme.onSurfaceVariant,
          ),
        ),
      ],
    );
  }
}

/// Fixed footer: the chosen slot, or why the button is disabled, and
/// «Reservar cancha».
class _ReserveFooter extends StatelessWidget {
  const _ReserveFooter({
    required this.selectionText,
    required this.isSubmitting,
    required this.onReserve,
  });

  final String? selectionText;
  final bool isSubmitting;
  final VoidCallback? onReserve;

  @override
  Widget build(BuildContext context) {
    final scheme = Theme.of(context).colorScheme;
    final textTheme = Theme.of(context).textTheme;
    return DecoratedBox(
      decoration: BoxDecoration(
        color: scheme.surface,
        border: Border(top: BorderSide(color: scheme.outlineVariant)),
      ),
      child: SafeArea(
        top: false,
        child: Padding(
          padding: const EdgeInsets.all(AppTokens.space4),
          child: Column(
            mainAxisSize: MainAxisSize.min,
            crossAxisAlignment: CrossAxisAlignment.stretch,
            children: [
              Text(
                selectionText ?? BookingText.chooseFreeSlot,
                style: selectionText == null
                    ? textTheme.bodySmall?.copyWith(
                        color: scheme.onSurfaceVariant,
                      )
                    : textTheme.labelMedium,
              ),
              const SizedBox(height: AppTokens.space3),
              AppButton(
                label: BookingText.reserve,
                loadingLabel: BookingText.reserving,
                isLoading: isSubmitting,
                onPressed: onReserve,
              ),
            ],
          ),
        ),
      ),
    );
  }
}
