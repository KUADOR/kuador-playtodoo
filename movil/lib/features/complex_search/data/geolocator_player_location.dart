import 'dart:async';

import 'package:geolocator/geolocator.dart';

import '../domain/complex_summary.dart';
import '../domain/player_location.dart';

/// [PlayerLocation] over the `geolocator` plugin.
///
/// The search needs a distance with one decimal, so a medium accuracy is
/// enough and gets a fix faster than a high one.
class GeolocatorPlayerLocation implements PlayerLocation {
  const GeolocatorPlayerLocation({this.timeLimit = defaultTimeLimit});

  static const Duration defaultTimeLimit = Duration(seconds: 15);

  /// Longest wait for a position before it counts as unavailable.
  final Duration timeLimit;

  @override
  Future<LocationPermissionStatus> checkPermission() async =>
      _statusOf(await Geolocator.checkPermission());

  @override
  Future<LocationPermissionStatus> requestPermission() async =>
      _statusOf(await Geolocator.requestPermission());

  @override
  Future<GeoPoint> currentPosition() async {
    if (!await Geolocator.isLocationServiceEnabled()) {
      throw const LocationServiceDisabled();
    }
    try {
      final position = await Geolocator.getCurrentPosition(
        locationSettings: LocationSettings(
          accuracy: LocationAccuracy.medium,
          timeLimit: timeLimit,
        ),
      );
      return GeoPoint(
        latitude: position.latitude,
        longitude: position.longitude,
      );
    } on LocationServiceDisabledException {
      throw const LocationServiceDisabled();
    } on TimeoutException {
      throw const LocationUnavailable();
    } on PermissionDeniedException {
      throw const LocationUnavailable();
    } on PositionUpdateException {
      throw const LocationUnavailable();
    }
  }

  @override
  Future<void> openAppSettings() => Geolocator.openAppSettings();

  @override
  Future<void> openLocationSettings() => Geolocator.openLocationSettings();

  static LocationPermissionStatus _statusOf(
    LocationPermission permission,
  ) => switch (permission) {
    LocationPermission.whileInUse ||
    LocationPermission.always => LocationPermissionStatus.granted,
    LocationPermission.deniedForever => LocationPermissionStatus.blocked,
    // `unableToDetermine` only happens on the web: asking is still possible.
    LocationPermission.denied ||
    LocationPermission.unableToDetermine => LocationPermissionStatus.notGranted,
  };
}
