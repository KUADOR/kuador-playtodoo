import '../domain/complex_summary.dart';

// Every text of the search, in Spanish with tuteo
// (docs/screens/platodo-97-busqueda-de-canchas-cercanas-con-horario.md, M1
// and M2, with the zone catalog of the solution design v5).

abstract final class ComplexSearchText {
  // M1 · Cerca de ti.
  static const String nearbyTitle = 'Cerca de ti';
  static const String introTitle = 'Encuentra canchas cerca';
  static const String introBody =
      'Usamos tu ubicación solo para ordenar por distancia.';
  static const String useMyLocation = 'Usar mi ubicación';
  static const String searchByZone = 'Buscar por ciudad o zona';
  static const String searchingNearby = 'Buscando complejos cercanos';
  static const String loadingMore = 'Cargando más complejos';
  static const String radiusExpanded = 'Ampliamos la búsqueda hasta 15 km.';
  static const String nearbyEmpty = 'No encontramos complejos a 15 km o menos.';
  static const String nearbyFailed =
      'No pudimos cargar los complejos. Revisa tu conexión.';
  static const String loadMoreFailed = 'No pudimos cargar más complejos.';
  static const String locationOff =
      'La ubicación de tu teléfono está desactivada.';
  static const String turnLocationOn = 'Activar ubicación';
  static const String locationUnavailable = 'No pudimos saber dónde estás.';
  static const String permissionBlocked =
      'Activa el permiso de ubicación en los ajustes de tu teléfono.';
  static const String openSettings = 'Abrir ajustes';
  static const String retry = 'Reintentar';

  // M2 · Buscar por ciudad o zona.
  static const String zoneSearchTitle = 'Buscar por ciudad o zona';
  static const String zoneFieldLabel = 'Ciudad o zona';
  static const String zoneFieldHelp = 'Escribe tu ciudad o zona.';
  static const String clearText = 'Borrar texto';
  static const String searchingSuggestions = 'Buscando sugerencias';
  static const String noSuggestions = 'No hay sugerencias.';
  static const String suggestionsFailed = 'No pudimos cargar las sugerencias.';
  static const String loadingZoneResults = 'Cargando complejos';
  static const String zoneFailed = 'No pudimos cargar los complejos.';
  static const String zoneNotFound =
      'Esa zona ya no está disponible. Elige otra.';
  static const String changeZone = 'Cambiar zona';

  // Tarjeta de complejo.
  static const String priceUnavailable = 'Precio no disponible';
}

/// «Complejos en Iñaquito, Quito».
String zoneResultsTitle(String zone) => 'Complejos en $zone';

/// «No encontramos complejos en Iñaquito, Quito.».
String zoneEmpty(String zone) => 'No encontramos complejos en $zone.';

/// «3 sugerencias», announced while the player types.
String suggestionCount(int count) =>
    count == 1 ? '1 sugerencia' : '$count sugerencias';

/// «12 complejos», announced when the results arrive.
String complexCount(int count) =>
    count == 1 ? '1 complejo' : '$count complejos';

const int _centsPerUnit = 100;
const String _decimalSeparator = ',';
const String _usdSymbol = r'$';

/// `$25,00`: USD with the decimal comma used in Ecuador. Any other currency
/// is shown with its ISO code, never converted.
String formatPrice(int cents, String currency) {
  final units = cents ~/ _centsPerUnit;
  final rest = (cents % _centsPerUnit).toString().padLeft(2, '0');
  final amount = '$units$_decimalSeparator$rest';
  return currency == 'USD' ? '$_usdSymbol$amount' : '$amount $currency';
}

/// `$25,00 – $40,00 / hora`, `$30,00 / hora` with a single price, or
/// «Precio no disponible».
String formatPriceRange(HourlyPriceRange? range) {
  if (range == null) return ComplexSearchText.priceUnavailable;
  final min = formatPrice(range.minCents, range.currency);
  if (range.isSinglePrice) return '$min / hora';
  return '$min – ${formatPrice(range.maxCents, range.currency)} / hora';
}

/// What screen readers hear for the price line.
String describePriceRange(HourlyPriceRange? range) {
  if (range == null) return ComplexSearchText.priceUnavailable;
  final min = formatPrice(range.minCents, range.currency);
  if (range.isSinglePrice) return 'precio $min por hora';
  return 'precios de $min a ${formatPrice(range.maxCents, range.currency)} '
      'por hora';
}

const int _metresPerKm = 1000;

/// `a 1,2 km`, or `a 850 m` below one kilometre.
String formatDistance(double km) {
  if (km < 1) return 'a ${(km * _metresPerKm).round()} m';
  return 'a ${km.toStringAsFixed(1).replaceAll('.', _decimalSeparator)} km';
}

/// The card is one button read as «{nombre}, {dirección}, precios de {mín} a
/// {máx} por hora, a {d} km».
String describeComplexCard(ComplexSummary complex) => [
  complex.name,
  complex.address,
  describePriceRange(complex.priceRange),
  if (complex.distanceKm != null) formatDistance(complex.distanceKm!),
].join(', ');
