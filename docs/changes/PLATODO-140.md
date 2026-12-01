# Cambios a documentos compartidos · PLATODO-140

Catálogo global, ubicaciones y sincronización (épica PLATODO-97, ADR-008). Migraciones `V12` a `V15` del esquema global, módulo Ubicaciones (`api/src/main/java/com/kuador/platodo/api/locations`) y `CatalogSyncListener` en Complejos y canchas.

## docs/architecture.md

En «Módulos», fila nueva «Ubicaciones»:

```
| Ubicaciones | Catálogo de ciudades (cantones) y zonas (parroquias urbanas y rurales) de Ecuador en el esquema global, carga inicial desde el DPA del INEC 2026 v2 (V15), listas públicas encadenadas y administración por Kuador con la capacidad `LOCATION_CATALOG_MANAGE` y auditoría en `location_change`. Nunca se elimina una ciudad o zona: se desactiva (D20) | `contracts/locations.openapi.yaml` (las sugerencias de zona las implementa la búsqueda, PLATODO-141) |
```

En «Esquema global», agregar a la lista de tablas por módulo: `location_city`, `location_zone` y `location_change` (Ubicaciones). En `complex_catalog` (Complejos y canchas) agregar: columnas públicas del perfil (`address`, `latitude`, `longitude`, `city_id`, `zone_id`, `min_price_cents`, `max_price_cents`, `cover_photo_url`, `profile_complete`, `profile_changed_at`), `active` (lo escribe el ciclo de vida) y `visible`, que ahora es una columna generada `active AND profile_complete` (D13).

En «Catálogo de eventos», párrafo de la épica PLATODO-97, agregar al final:

```
El consumidor de `PublicProfileChanged` es `CatalogSyncListener` (Complejos y canchas): escucha `AFTER_COMMIT` (con `fallbackExecution` si se publica sin transacción), escribe en una transacción global nueva (`REQUIRES_NEW`) y reintenta 3 veces (0,1 s, 0,2 s y 0,4 s). Si se agotan los reintentos registra el error con el `tenantId` y no lo propaga: el cambio del complejo ya está confirmado. Un snapshot más viejo que el aplicado (`profile_changed_at`) no cambia la fila. El ciclo de vida (`TenantStatusChanged`, síncrono) escribe solo `active` y el subdominio; ambos bloquean la fila antes de escribir.
```

En «Identidad y acceso», capacidades (ADR-017): agregar `LOCATION_CATALOG_MANAGE` (administrar el catálogo de ubicaciones; delegable, desactivada al inicio).

En ADR-002 (línea 271, «Un endpoint de tenant pedido en el host global…»), agregar: «`/api/v1/locations/**` y `/api/v1/public/locations/**` (catálogo de ubicaciones) son del host global (`TenancyApiPaths`).»

## docs/adr/ADR-008-catalogo-global-de-complejos.md

En D24, reemplazar `[POR DEFINIR: URL exacta y versión del archivo DPA; la confirma PLATODO-140]` por:

```
Fuente confirmada en PLATODO-140: INEC, «Clasificador Geográfico Estadístico» 2026 v2 (https://www.ecuadorencifras.gob.ec/documentos/web-inec/Cartografia/Clasificador_Geografico/CLASIFICADOR_GEOGRAFICO_2026.zip, descargado el 2026-11-30), cargado por la migración `V15__load_location_catalog_from_inec_dpa_2026.sql`: 223 ciudades y 1258 zonas (433 urbanas y 825 rurales). La cabecera cantonal se omite en los 59 cantones que tienen parroquias urbanas, porque es la suma de ellas; Bolívar y Olmedo llevan la provincia entre paréntesis porque el nombre de ciudad es único en el país; el cantón 1701 se guarda como «Quito».
```

En «Consecuencias», agregar: «Con V14, un complejo activo deja de ser visible hasta que su perfil público esté completo (D13); `visible` es una columna generada `active AND profile_complete`.»

## docs/glossary.md

Agregar:

- **Código DPA:** código de la división político-administrativa del INEC: 4 dígitos para el cantón (ciudad) y 6 para la parroquia (zona).
- **Cabecera cantonal:** parroquia urbana sede del cantón (código terminado en 50). En el catálogo es una zona solo si el cantón no tiene parroquias urbanas.

## backoffice (para PLATODO-148)

`GET /platform/me` y `GET /platform/operator-capabilities` ya devuelven `LOCATION_CATALOG_MANAGE`. Falta su texto en español en `capability-texts.ts` y sumarla al tipo `Capability` de `platform-user.ts`; mientras tanto la pantalla de permisos muestra la clave con la descripción de la api.
