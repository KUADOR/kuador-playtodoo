import 'package:flutter/foundation.dart';
import 'package:material_ui/material_ui.dart';

import '../features/booking/booking_preview_screen.dart';
import '../features/complex_detail/complex_detail_preview_screen.dart';
import '../features/complex_search/complex_search_preview_screen.dart';
import '../features/design_catalog/design_catalog_screen.dart';
import '../features/home/home_screen.dart';
import '../features/tenant/tenant_entry_screen.dart';
import '../features/tenant/tenant_preview_screen.dart';
import 'player_search.dart';

abstract final class AppRoutes {
  /// «Cerca de ti» on the real api: the start of the app.
  static const String home = '/';

  /// Menu of the debug tools, where debug builds start.
  static const String developerMenu = '/developer-menu';
  static const String complexDetailPreview = '/complex-detail-preview';
  static const String designCatalog = '/design-catalog';
  static const String bookingPreview = '/booking-preview';
  static const String tenantPreview = '/tenant-preview';
  static const String tenantEntry = '/tenant-entry';
  static const String complexSearchPreview = '/complex-search-preview';
}

/// Named routes of the app. The player starts on «Cerca de ti» against the
/// real api. The developer menu, the design catalog, the previews against
/// the contract mocks (booking flow, complex states, search and detail of
/// complexes) and the entry to a complex by its subdomain only exist when
/// [enableDesignCatalog] is true, which by default means debug builds.
Map<String, WidgetBuilder> buildAppRoutes({
  bool enableDesignCatalog = kDebugMode,
}) {
  return {
    AppRoutes.home: (_) => PlayerSearch.live(),
    if (enableDesignCatalog) AppRoutes.developerMenu: (_) => const HomeScreen(),
    if (enableDesignCatalog)
      AppRoutes.complexDetailPreview: (_) => const ComplexDetailPreviewScreen(),
    if (enableDesignCatalog)
      AppRoutes.designCatalog: (_) => const DesignCatalogScreen(),
    if (enableDesignCatalog)
      AppRoutes.bookingPreview: (_) => const BookingPreviewScreen(),
    if (enableDesignCatalog)
      AppRoutes.tenantPreview: (_) => const TenantPreviewScreen(),
    if (enableDesignCatalog)
      AppRoutes.tenantEntry: (_) => const TenantEntryScreen(),
    if (enableDesignCatalog)
      AppRoutes.complexSearchPreview: (_) => const ComplexSearchPreviewScreen(),
  };
}
