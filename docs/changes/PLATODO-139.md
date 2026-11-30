# Cambios a documentos compartidos · PLATODO-139

Contrato público, eventos y ADR de la épica PLATODO-97 (búsqueda de canchas cercanas). Detalle: `docs/adr/ADR-008-catalogo-global-de-complejos.md`.

## docs/architecture.md

En «Decisiones (ADR)», reemplazar la línea de ADR-008 por:

```
- **ADR-008 · Catálogo global de complejos para la búsqueda de cercanos** (2026-11-30, propuesto): la búsqueda por cercanía, por zona y las sugerencias leen solo el esquema global (`complex_catalog`, `location_city`, `location_zone`) con columnas públicas, como excepción justificada a «no mezclar datos de distintos complejos en una consulta». Detalle, canchas, fotos y disponibilidad se leen solo en el esquema del complejo resuelto por subdominio. El catálogo se sincroniza con `PublicProfileChanged` (después del commit, upsert idempotente) y con `TenantStatusChanged` (síncrono, ADR-014). Detalle, decisiones D1 a D24 y alternativas: `docs/adr/ADR-008-catalogo-global-de-complejos.md`.
```

En «Búsqueda de complejos cercanos entre tenants (propuesta, a confirmar)»: cambiar el título a «Búsqueda de complejos cercanos entre tenants (ADR-008)» y reemplazar los `[POR DEFINIR]` por lo decidido: contenido del catálogo (subdominio, nombre, dirección, latitud y longitud, ciudad y zona por id, rango de precios por hora en centavos de USD, foto de portada, completo, activo, visible), distancia con filtro de caja y haversine sin PostGIS (D3), el complejo marca el punto en el mapa y elige ciudad y zona de un catálogo (D12), y la disponibilidad se ve solo al entrar al complejo.

En «Catálogo de eventos», agregar la fila:

```
| `PublicProfileChanged` | Complejos y canchas | Cambian nombre, dirección, punto, ciudad o zona, fotos o precios de las canchas | `tenantId`, `subdomain`, `name`, `address`, `location`, `cityId`, `zoneId`, `hourlyPrices`, `coverPhotoUrl`, `complete`, `occurredAt` |
```

y, después del párrafo de la épica PLATODO-27, el párrafo:

```
Eventos de la épica PLATODO-97 (ADR-008): `PublicProfileChanged` se escucha `AFTER_COMMIT` y lo consume el sincronizador del catálogo global con un upsert idempotente por `tenant_id`; si falla, registra y reintenta sin revertir el cambio del complejo. `TenantStatusChanged` no cambia y sigue síncrono. Contratos REST: `contracts/public-complexes.openapi.yaml` y `contracts/locations.openapi.yaml`.
```

En «Módulos»:

- Fila «Complejos y canchas», columna «API pública»: `contracts/public-complexes.openapi.yaml` (etiquetas «Public complex» y «Public profile»); evento `PublicProfileChanged` (`complexes.domain.event`).
- Nueva fila «Catálogo público»: búsqueda de cercanos, por zona y sugerencias sobre el esquema global; sincronizador del catálogo. API pública: `contracts/public-complexes.openapi.yaml` (etiqueta «Search»).
- Nueva fila «Ubicaciones»: catálogo de ciudades (cantones) y zonas (parroquias urbanas y rurales) de Ecuador, fuente DPA del INEC, administrado por Kuador con auditoría. API pública: `contracts/locations.openapi.yaml`.
- Fila «Identidad y acceso»: agregar la capacidad `LOCATION_CATALOG_MANAGE` (ADR-017) cuando se implemente.

## docs/glossary.md

Agregar:

- **Catálogo global de complejos:** copia en el esquema global de los datos públicos de cada complejo, usada solo para buscar (ADR-008).
- **Ciudad:** cantón de Ecuador en el catálogo de ubicaciones.
- **Zona:** parroquia urbana o rural de Ecuador en el catálogo de ubicaciones; pertenece a una ciudad.
- **Perfil completo:** el complejo tiene nombre, dirección, punto, zona y al menos una foto; solo así aparece en la búsqueda.

## contracts/platform-backoffice.openapi.yaml (lo hace la tarea que implemente la capacidad)

Agregar `LOCATION_CATALOG_MANAGE` al enum `Capability`.
