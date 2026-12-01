import '../domain/public_complex.dart';

// Every text of the complex detail (M3), in Spanish with tuteo
// (docs/screens/platodo-97-busqueda-de-canchas-cercanas-con-horario.md and
// the solution design v5: USD per hour).

abstract final class ComplexDetailText {
  static const String loading = 'Cargando el complejo';
  static const String courtsTitle = 'Canchas';
  static const String seeSlots = 'Ver horarios';
  static const String noCourts =
      'Este complejo todavía no tiene canchas disponibles.';
  static const String findAnotherComplex = 'Buscar otro complejo';
  static const String loadFailed = 'No pudimos cargar este complejo.';
  static const String retry = 'Reintentar';
  static const String priceUnavailable = 'Precio no disponible';
  static const String previousPhoto = 'Foto anterior';
  static const String nextPhoto = 'Foto siguiente';
}

/// «Foto 2 de 3 de Canchas El Sol» for the zero-based [index].
String photoLabel(String complexName, int index, int total) =>
    'Foto ${index + 1} de $total de $complexName';

/// «Iñaquito, Quito», or null while the profile has no zone.
String? zoneAndCity(PublicComplex complex) {
  final zone = complex.zoneName;
  final city = complex.cityName;
  if (zone == null || city == null) return null;
  return '$zone, $city';
}

const int _centsPerUnit = 100;
const String _decimalSeparator = ',';
const String _usdCode = 'USD';
const String _usdSymbol = r'$';

/// `$25,00`: USD with the decimal comma used in Ecuador. Any other currency
/// is shown with its ISO code, never converted.
String formatPrice(int cents, String currency) {
  final units = cents ~/ _centsPerUnit;
  final rest = (cents % _centsPerUnit).toString().padLeft(2, '0');
  final amount = '$units$_decimalSeparator$rest';
  return currency == _usdCode ? '$_usdSymbol$amount' : '$amount $currency';
}

/// `$25,00 / hora`, or «Precio no disponible».
String formatCourtPrice(PublicCourt court) {
  final cents = court.pricePerHourCents;
  if (cents == null) return ComplexDetailText.priceUnavailable;
  return '${formatPrice(cents, court.currency)} / hora';
}

/// What screen readers hear for the price of a court.
String describeCourtPrice(PublicCourt court) {
  final cents = court.pricePerHourCents;
  if (cents == null) return ComplexDetailText.priceUnavailable;
  return '${formatPrice(cents, court.currency)} por hora';
}

/// `$25,00 – $40,00 / hora` from the cheapest to the dearest priced court,
/// a single price when they all cost the same, or «Precio no disponible».
String formatComplexPriceRange(List<PublicCourt> courts) {
  final priced = [
    for (final court in courts)
      if (court.pricePerHourCents != null) court,
  ];
  if (priced.isEmpty) return ComplexDetailText.priceUnavailable;
  priced.sort((a, b) => a.pricePerHourCents!.compareTo(b.pricePerHourCents!));
  final cheapest = priced.first;
  final dearest = priced.last;
  final min = formatPrice(cheapest.pricePerHourCents!, cheapest.currency);
  if (cheapest.pricePerHourCents == dearest.pricePerHourCents) {
    return '$min / hora';
  }
  final max = formatPrice(dearest.pricePerHourCents!, dearest.currency);
  return '$min – $max / hora';
}

/// A court card is one button read as «Cancha 1, $25,00 por hora, Ver
/// horarios».
String describeCourtCard(PublicCourt court) =>
    '${court.name}, ${describeCourtPrice(court)}, ${ComplexDetailText.seeSlots}';
