# Cambios de despliegue · PLATODO-147

Perfil público del complejo en `app` (W1 y W2). No agrega servicios, puertos ni dominios.

## Variables

| Nombre | Pieza | Entornos | Secreto | Notas |
|---|---|---|---|---|
| `VITE_MAPTILER_API_KEY` | app (build) | pruebas, producción | sí (no va al repositorio) | Ya acordada y documentada en `docs/deployment/changes/PLATODO-144.md`. Desde este PR `app` la lee para las teselas de MapTiler; sin ella usa OpenStreetMap, que solo vale para desarrollo |

## Dependencias

- `leaflet` 1.9.4 en `app` (npm). Las teselas se piden desde el navegador a `api.maptiler.com` (o a
  `tile.openstreetmap.org` en desarrollo): si el proxy o el sitio definen una política de contenido (CSP), deben
  permitir esas imágenes.

## Qué hacer al desplegar

- **Local y desarrollo:** nada. El perfil público se ve en `/dev/public-profile` contra los mocks.
- **Pruebas y producción:** nada nuevo mientras la pantalla no tenga ruta real (llega con la navegación y la sesión
  de la web del complejo, PLATODO-149). Antes de esa integración: cargar `VITE_MAPTILER_API_KEY` como indica
  PLATODO-144 y reconstruir `app`.
