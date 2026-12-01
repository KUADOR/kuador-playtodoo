import 'package:flutter_test/flutter_test.dart';
import 'package:playtodoo/features/complex_search/domain/complex_summary.dart';
import 'package:playtodoo/features/complex_search/presentation/complex_search_text.dart';

void main() {
  const range = HourlyPriceRange(
    minCents: 2500,
    maxCents: 4050,
    currency: 'USD',
  );
  const single = HourlyPriceRange(
    minCents: 3000,
    maxCents: 3000,
    currency: 'USD',
  );

  test('shows the price range per hour, lowest first', () {
    expect(formatPriceRange(range), r'$25,00 – $40,50 / hora');
  });

  test('shows a single price when every court costs the same', () {
    expect(formatPriceRange(single), r'$30,00 / hora');
  });

  test('says the price is not available without prices', () {
    expect(formatPriceRange(null), 'Precio no disponible');
  });

  test('shows the distance with one decimal, or metres below 1 km', () {
    expect(formatDistance(1.26), 'a 1,3 km');
    expect(formatDistance(12.4), 'a 12,4 km');
    expect(formatDistance(0.85), 'a 850 m');
  });

  test('reads the card as one sentence, distance only when known', () {
    const nearby = ComplexSummary(
      subdomain: 'canchas-el-sol',
      name: 'Canchas El Sol',
      address: 'Av. Amazonas N34-120',
      cityName: 'Quito',
      zoneName: 'Iñaquito',
      priceRange: range,
      coverPhotoUrl: 'https://example.test/cover',
      distanceKm: 1.2,
    );
    const inZone = ComplexSummary(
      subdomain: 'canchas-el-sol',
      name: 'Canchas El Sol',
      address: 'Av. Amazonas N34-120',
      cityName: 'Quito',
      zoneName: 'Iñaquito',
      priceRange: single,
      coverPhotoUrl: 'https://example.test/cover',
    );

    expect(
      describeComplexCard(nearby),
      r'Canchas El Sol, Av. Amazonas N34-120, precios de $25,00 a $40,50 '
      'por hora, a 1,2 km',
    );
    expect(
      describeComplexCard(inZone),
      r'Canchas El Sol, Av. Amazonas N34-120, precio $30,00 por hora',
    );
  });
}
