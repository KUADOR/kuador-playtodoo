# Cambios a documentos compartidos · PLATODO-141

Búsqueda de cercanos, por zona y sugerencias (épica PLATODO-97, ADR-008). Implementa la etiqueta «Search» de `contracts/public-complexes.openapi.yaml` (`GET /public/complexes/nearby` y `GET /public/complexes/by-zone`) y `GET /public/locations/zones/suggestions` de `contracts/locations.openapi.yaml`, en el host global y sin sesión. Los contratos no cambian. No cambia el despliegue: no hay variables, servicios ni migraciones nuevas (usa los índices parciales de V14).

## docs/architecture.md

En «Módulos», fila «Complejos y canchas», columna «API pública», agregar:

```
Búsqueda en el host global (`contracts/public-complexes.openapi.yaml`, etiqueta «Search», y las sugerencias de zona de `contracts/locations.openapi.yaml`): casos de uso `SearchNearbyComplexes`, `ListComplexesByZone` y `SuggestZones` (`complexes.application.search`), con la regla de radio en `complexes.domain.search` y el adaptador `SqlComplexSearchCatalog`, que solo lee `complex_catalog`, `location_zone` y `location_city` del esquema global (excepción de consulta de ADR-008, verificada por `SearchQueriesReadOnlyGlobalTablesTest`).
```

La fila nueva «Catálogo público» que proponía PLATODO-139 no se crea como módulo aparte: el catálogo (`complex_catalog`) y su sincronización ya viven en «Complejos y canchas» (PLATODO-140), y la búsqueda queda junto a su dueño de datos. Las sugerencias normalizan el texto con `LocationSearchText` de Ubicaciones, la misma regla con la que se guarda `search_name` (D6).

En «Búsqueda de complejos cercanos entre tenants (ADR-008)», agregar:

```
Distancia: caja de búsqueda sobre el índice parcial `complex_catalog_visible_point_idx` (límites enlazados como `numeric`, como las columnas) y luego haversine en SQL con el radio medio de la Tierra (6371,0088 km), redondeada a dos decimales. Radio: se cuentan los visibles a 10 km y, si son menos de 10, se lista a 15 km (`radiusExpanded`). Orden: distancia y subdominio; por zona, nombre y subdominio. Una zona inactiva, o de una ciudad inactiva, responde `404 ZONE_NOT_FOUND` en la búsqueda por zona y no se sugiere; los complejos que la usan siguen en la búsqueda por cercanía. La ubicación del jugador no se guarda ni se escribe en logs ni en los mensajes de error.
```

En ADR-002 (línea 271, «Un endpoint de tenant pedido en el host global…»), agregar: «`/api/v1/public/complexes/**` (búsqueda de cercanos y por zona) es del host global (`TenancyApiPaths`).»
