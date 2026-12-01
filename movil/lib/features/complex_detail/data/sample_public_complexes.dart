import '../domain/public_complex.dart';
import 'in_memory_public_complex_api.dart';

/// Sample complexes for the debug preview against the contract mock.
///
/// It is not business data: names, addresses, courts and prices are the
/// examples of `contracts/public-complexes.openapi.yaml` (the subdomains are
/// the ones of the search preview), plus complexes named «de prueba». The
/// photo URLs are the contract examples, which do not resolve: the preview
/// shows the placeholder of a photo that fails.
abstract final class SamplePublicComplexes {
  /// Offset of `America/Guayaquil`, as in the contract examples.
  static const Duration utcOffset = Duration(hours: -5);

  /// Opening hours of every sample court.
  static const CourtHours hours = CourtHours(
    opensAt: Duration(hours: 8),
    closesAt: Duration(hours: 23),
  );

  static const String canchasElSol = 'canchas-el-sol';
  static const String laEsquina = 'complejo-la-esquina';
  static const String withoutCourts = 'complejo-de-prueba-1';

  static const String _photoBase = 'api/v1/public/complex/photos';

  static String _photoUrl(String subdomain, String id) =>
      'https://$subdomain.playtodoo.com/$_photoBase/$id';

  static final Map<String, PublicComplex> bySubdomain = {
    canchasElSol: PublicComplex(
      name: 'Canchas El Sol',
      address: 'Av. Amazonas N34-120 y Av. Atahualpa',
      zoneName: 'Iñaquito',
      cityName: 'Quito',
      photos: [
        for (final id in [
          '3f2b8c1d-5e6f-4a7b-8c9d-0e1f2a3b4c5d',
          '5d4c3b2a-1f0e-4d9c-8b7a-6f5e4d3c2b1a',
          '9b8a7c6d-5e4f-4a3b-8c2d-1e0f9a8b7c6d',
        ])
          ComplexPhoto(id: id, url: _photoUrl(canchasElSol, id)),
      ],
      courts: const [
        PublicCourt(
          id: '6d5c4b3a-2f1e-4d0c-9b8a-7f6e5d4c3b2a',
          name: 'Cancha 1',
          pricePerHourCents: 2500,
          currency: 'USD',
        ),
        PublicCourt(
          id: '8e7d6c5b-4a3f-4e2d-8c1b-0a9f8e7d6c5b',
          name: 'Cancha 2 (sintética)',
          pricePerHourCents: 4000,
          currency: 'USD',
        ),
      ],
    ),
    laEsquina: PublicComplex(
      name: 'Complejo La Esquina',
      address: 'Calle Japón E5-30 y Av. Naciones Unidas',
      zoneName: 'Iñaquito',
      cityName: 'Quito',
      photos: [
        ComplexPhoto(
          id: '7a1b2c3d-4e5f-4a6b-9c8d-1e2f3a4b5c6d',
          url: _photoUrl(laEsquina, '7a1b2c3d-4e5f-4a6b-9c8d-1e2f3a4b5c6d'),
        ),
      ],
      courts: const [
        PublicCourt(
          id: '1a2b3c4d-5e6f-4a7b-8c9d-0e1f2a3b4c5e',
          name: 'Cancha de prueba',
          pricePerHourCents: 3000,
          currency: 'USD',
        ),
      ],
    ),
    withoutCourts: PublicComplex(
      name: 'Complejo de prueba 1',
      address: 'Dirección de prueba 1',
      zoneName: 'Iñaquito',
      cityName: 'Quito',
      photos: [
        ComplexPhoto(
          id: '2b3c4d5e-6f7a-4b8c-9d0e-1f2a3b4c5d6e',
          url: _photoUrl(withoutCourts, '2b3c4d5e-6f7a-4b8c-9d0e-1f2a3b4c5d6e'),
        ),
      ],
      courts: const [],
    ),
  };

  /// Opening hours of every court of [complex].
  static Map<String, CourtHours> hoursOf(PublicComplex complex) => {
    for (final court in complex.courts) court.id: hours,
  };
}
