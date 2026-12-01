import 'complex_summary.dart';

/// Whether the app may read the location of the device.
enum LocationPermissionStatus {
  /// Not granted yet, and the system dialog can still be shown.
  notGranted,

  /// Granted while the app is in use.
  granted,

  /// Denied for good: only the settings of the phone can grant it.
  blocked,
}

/// The location services of the phone are off.
class LocationServiceDisabled implements Exception {
  const LocationServiceDisabled();

  @override
  String toString() => 'LocationServiceDisabled';
}

/// The position could not be obtained (timeout or platform error).
class LocationUnavailable implements Exception {
  const LocationUnavailable();

  @override
  String toString() => 'LocationUnavailable';
}

/// Location of the player. It is used for the search only and never stored
/// nor logged (ADR-008, D11).
abstract interface class PlayerLocation {
  Future<LocationPermissionStatus> checkPermission();

  /// Shows the system dialog when it can; answers the resulting status.
  Future<LocationPermissionStatus> requestPermission();

  /// Current position. Throws [LocationServiceDisabled] or
  /// [LocationUnavailable].
  Future<GeoPoint> currentPosition();

  /// Opens the settings of the app, to grant a blocked permission.
  Future<void> openAppSettings();

  /// Opens the location settings of the phone, to turn location on.
  Future<void> openLocationSettings();
}
