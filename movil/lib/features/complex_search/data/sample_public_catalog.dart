import '../domain/complex_summary.dart';
import 'in_memory_public_catalog.dart';

/// Sample data for the debug preview of the search against the contract mock.
///
/// It is not business data: names, addresses and prices are the examples of
/// `contracts/public-complexes.openapi.yaml` plus complexes named «de prueba»,
/// placed around [center] so that the preview shows the widened radius and
/// the paging.
abstract final class SamplePublicCatalog {
  /// The player point of the contract examples (Quito).
  static const GeoPoint center = GeoPoint(
    latitude: -0.1807,
    longitude: -78.4678,
  );

  /// About one kilometre of latitude, in degrees.
  static const double _kmInDegrees = 0.009;

  static const CatalogZone inaquito = CatalogZone(
    id: '1c2d3e4f-5a6b-4c7d-8e9f-0a1b2c3d4e5f',
    cityId: '0a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c4d',
    name: 'Iñaquito',
    cityName: 'Quito',
  );
  static const CatalogZone ponceano = CatalogZone(
    id: '2d3e4f5a-6b7c-4d8e-9f0a-1b2c3d4e5f6a',
    cityId: '0a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c4d',
    name: 'Ponceano',
    cityName: 'Quito',
  );
  static const CatalogZone calderon = CatalogZone(
    id: '7e8f9a0b-1c2d-4e3f-8a4b-5c6d7e8f9a0b',
    cityId: '0a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c4d',
    name: 'Calderón',
    cityName: 'Quito',
  );
  static const CatalogZone tarqui = CatalogZone(
    id: '3e4f5a6b-7c8d-4e9f-8a1b-2c3d4e5f6a7b',
    cityId: '2b3c4d5e-6f7a-4b8c-9d0e-1f2a3b4c5d6e',
    name: 'Tarqui',
    cityName: 'Guayaquil',
  );

  static const List<CatalogZone> zones = [inaquito, ponceano, calderon, tarqui];

  static InMemoryPublicCatalog build({Duration latency = Duration.zero}) =>
      InMemoryPublicCatalog(
        complexes: complexes,
        zones: zones,
        latency: latency,
      );

  static final List<CatalogComplex> complexes = [
    _complex(
      'canchas-el-sol',
      'Canchas El Sol',
      'Av. Amazonas N34-120 y Av. Atahualpa',
      inaquito,
      northKm: 1.2,
      prices: (2500, 4000),
    ),
    _complex(
      'complejo-la-esquina',
      'Complejo La Esquina',
      'Calle Japón E5-30 y Av. Naciones Unidas',
      inaquito,
      northKm: 2.75,
      prices: (3000, 3000),
    ),
    for (var i = 1; i <= 4; i++)
      _complex(
        'complejo-de-prueba-$i',
        'Complejo de prueba $i',
        'Dirección de prueba $i',
        inaquito,
        northKm: 3.0 + i,
        prices: (2000, 3500),
      ),
    _complex(
      'cancha-norte',
      'Cancha Norte',
      'Av. Galo Plaza Lasso N60-45',
      ponceano,
      northKm: 12.4,
      prices: null,
    ),
    for (var i = 5; i <= 8; i++)
      _complex(
        'complejo-de-prueba-$i',
        'Complejo de prueba $i',
        'Dirección de prueba $i',
        calderon,
        northKm: 9.0 + i,
        prices: (1800, 2800),
      ),
    _complex(
      'complejo-de-prueba-lejano',
      'Complejo de prueba lejano',
      'Dirección de prueba lejana',
      tarqui,
      northKm: 270,
      prices: (2500, 2500),
    ),
  ];

  static CatalogComplex _complex(
    String subdomain,
    String name,
    String address,
    CatalogZone zone, {
    required double northKm,
    required (int, int)? prices,
  }) => CatalogComplex(
    subdomain: subdomain,
    name: name,
    address: address,
    zone: zone,
    location: GeoPoint(
      latitude: center.latitude + northKm * _kmInDegrees,
      longitude: center.longitude,
    ),
    priceRange: prices == null
        ? null
        : HourlyPriceRange(
            minCents: prices.$1,
            maxCents: prices.$2,
            currency: 'USD',
          ),
    coverPhotoUrl:
        'https://$subdomain.playtodoo.com/api/v1/public/complex/photos/cover',
  );
}
