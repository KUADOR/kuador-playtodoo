import 'package:material_ui/material_ui.dart';

import 'data/geolocator_player_location.dart';
import 'data/sample_public_catalog.dart';
import 'domain/complex_summary.dart';
import 'domain/player_location.dart';
import 'presentation/nearby_screen.dart';

/// Debug-only entry to try M1 and M2 against the contract mock, until the
/// app talks to the real `api` (PLATODO-149). The permission flow is the one
/// of the device; the position is the sample point of the contract examples,
/// so the sample complexes are always near.
class ComplexSearchPreviewScreen extends StatefulWidget {
  const ComplexSearchPreviewScreen({super.key});

  static const Duration _sampleLatency = Duration(milliseconds: 600);

  /// Shown on a card tap while the detail of the complex (M3, PLATODO-146)
  /// does not exist.
  static String detailPending(String complex) =>
      'El detalle de $complex llega con la pantalla del complejo.';

  @override
  State<ComplexSearchPreviewScreen> createState() =>
      _ComplexSearchPreviewScreenState();
}

class _ComplexSearchPreviewScreenState
    extends State<ComplexSearchPreviewScreen> {
  final _catalog = SamplePublicCatalog.build(
    latency: ComplexSearchPreviewScreen._sampleLatency,
  );

  @override
  Widget build(BuildContext context) {
    return NearbyScreen(
      searchApi: _catalog,
      suggestionsApi: _catalog,
      location: const _SamplePointLocation(GeolocatorPlayerLocation()),
      onComplexSelected: (context, complex) => ScaffoldMessenger.of(context)
          .showSnackBar(
            SnackBar(
              content: Text(
                ComplexSearchPreviewScreen.detailPending(complex.name),
              ),
            ),
          ),
    );
  }
}

/// The device permission flow with the sample point as position.
class _SamplePointLocation implements PlayerLocation {
  const _SamplePointLocation(this._device);

  final PlayerLocation _device;

  @override
  Future<LocationPermissionStatus> checkPermission() =>
      _device.checkPermission();

  @override
  Future<LocationPermissionStatus> requestPermission() =>
      _device.requestPermission();

  @override
  Future<GeoPoint> currentPosition() async => SamplePublicCatalog.center;

  @override
  Future<void> openAppSettings() => _device.openAppSettings();

  @override
  Future<void> openLocationSettings() => _device.openLocationSettings();
}
