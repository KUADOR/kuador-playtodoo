import 'package:material_ui/material_ui.dart';

import '../../app/app_routes.dart';
import '../../core/design/tokens.g.dart';
import '../../shared/ui/app_button.dart';

/// Startup screen until the player features exist.
class HomeScreen extends StatelessWidget {
  const HomeScreen({super.key, required this.showDesignCatalogLink});

  final bool showDesignCatalogLink;

  static const String tenantEntryLabel = 'Entrar a un complejo por subdominio';
  static const String complexDetailLabel =
      'Ver un complejo con datos de prueba';
  static const String complexSearchLabel = 'Buscar canchas con datos de prueba';

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      body: SafeArea(
        child: Center(
          child: Padding(
            padding: const EdgeInsets.all(AppTokens.space4),
            child: Column(
              mainAxisSize: MainAxisSize.min,
              children: [
                Text(
                  'Playtodoo',
                  style: Theme.of(context).textTheme.displaySmall,
                ),
                if (showDesignCatalogLink) ...[
                  const SizedBox(height: AppTokens.space5),
                  AppButton(
                    label: 'Ver catálogo de diseño',
                    variant: AppButtonVariant.secondary,
                    onPressed: () =>
                        Navigator.of(context)
                            .pushNamed(AppRoutes.designCatalog),
                  ),
                  const SizedBox(height: AppTokens.space3),
                  AppButton(
                    label: complexSearchLabel,
                    variant: AppButtonVariant.secondary,
                    onPressed: () =>
                        Navigator.of(context)
                            .pushNamed(AppRoutes.complexSearchPreview),
                  ),
                  const SizedBox(height: AppTokens.space3),
                  AppButton(
                    label: 'Probar reserva con datos de prueba',
                    variant: AppButtonVariant.secondary,
                    onPressed: () =>
                        Navigator.of(context)
                            .pushNamed(AppRoutes.bookingPreview),
                  ),
                  const SizedBox(height: AppTokens.space3),
                  AppButton(
                    label: 'Probar estados del complejo',
                    variant: AppButtonVariant.secondary,
                    onPressed: () =>
                        Navigator.of(context)
                            .pushNamed(AppRoutes.tenantPreview),
                  ),
                  const SizedBox(height: AppTokens.space3),
                  AppButton(
                    label: tenantEntryLabel,
                    variant: AppButtonVariant.secondary,
                    onPressed: () =>
                        Navigator.of(context).pushNamed(AppRoutes.tenantEntry),
                  ),
                  const SizedBox(height: AppTokens.space3),
                  AppButton(
                    label: complexDetailLabel,
                    variant: AppButtonVariant.secondary,
                    onPressed: () =>
                        Navigator.of(context)
                            .pushNamed(AppRoutes.complexDetailPreview),
                  ),
                ],
              ],
            ),
          ),
        ),
      ),
    );
  }
}
