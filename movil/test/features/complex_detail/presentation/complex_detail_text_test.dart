import 'package:flutter_test/flutter_test.dart';
import 'package:playtodoo/features/complex_detail/domain/public_complex.dart';
import 'package:playtodoo/features/complex_detail/presentation/complex_detail_text.dart';

PublicCourt _court(int? cents) => PublicCourt(
  id: 'court-$cents',
  name: 'Cancha',
  pricePerHourCents: cents,
  currency: 'USD',
);

void main() {
  test('prices are USD per hour with the decimal comma', () {
    expect(formatPrice(2500, 'USD'), r'$25,00');
    expect(formatPrice(3050, 'USD'), r'$30,50');
    expect(formatCourtPrice(_court(2500)), r'$25,00 / hora');
    expect(describeCourtPrice(_court(2500)), r'$25,00 por hora');
  });

  test('a court without price says so', () {
    expect(formatCourtPrice(_court(null)), 'Precio no disponible');
  });

  test('the complex shows the range from the cheapest to the dearest court, '
      'ignoring courts without price', () {
    expect(
      formatComplexPriceRange([_court(4000), _court(null), _court(2500)]),
      r'$25,00 – $40,00 / hora',
    );
  });

  test('the same price on every court is shown once', () {
    expect(
      formatComplexPriceRange([_court(3000), _court(3000)]),
      r'$30,00 / hora',
    );
  });

  test('no priced court gives «Precio no disponible»', () {
    expect(formatComplexPriceRange([_court(null)]), 'Precio no disponible');
    expect(formatComplexPriceRange(const []), 'Precio no disponible');
  });

  test('labels for screen readers', () {
    expect(photoLabel('Canchas El Sol', 1, 3), 'Foto 2 de 3 de Canchas El Sol');
    expect(
      describeCourtCard(_court(2500)),
      r'Cancha, $25,00 por hora, Ver horarios',
    );
  });
}
