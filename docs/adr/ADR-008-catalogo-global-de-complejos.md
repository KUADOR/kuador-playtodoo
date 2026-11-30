# ADR-008 · Catálogo global de complejos para la búsqueda de cercanos

- **Estado:** propuesto (lo aprueba una persona en la puerta del tablero). La excepción de consulta sobre el catálogo requiere además la aprobación del responsable técnico o del Equipo Kuador antes de PLATODO-140.
- **Fecha:** 2026-11-30
- **Épica:** PLATODO-97 · Búsqueda de canchas cercanas con horario libre («Diseño de la solución» v5, `docs/solution/platodo-97-busqueda-de-canchas-cercanas-con-horario.md`).
- **Tarea:** PLATODO-139 · Contrato público, eventos y ADR.
- **Confirma:** la propuesta de ADR-008 en `docs/architecture.md` («Búsqueda de complejos cercanos entre tenants»).
- **Respeta:** ADR-001 (Schema per Tenant), ADR-002 (subdominio), ADR-007 (monolito modular y Spring Events), ADR-014 (`TenantStatusChanged` síncrono).
- **Contratos:** `contracts/public-complexes.openapi.yaml` y `contracts/locations.openapi.yaml`.

## Contexto

El jugador busca complejos activos cerca de su ubicación (10 km, ampliable a 15 km hasta completar 10 resultados) o en una zona elegida de un catálogo de Ecuador, y entra a un complejo para ver canchas, precios y horarios libres sin sesión. Con Schema per Tenant, los datos de cada complejo viven en su esquema: buscar «los cercanos» recorriendo cada esquema sería lento y tocaría más esquemas de los necesarios.

Desde PLATODO-86 ya existe `complex_catalog` en el esquema global (subdominio, nombre y visibilidad), alineado con el ciclo de vida por `TenantStatusChanged` síncrono (ADR-014). Falta la ubicación, la zona, los precios, la foto y la regla de perfil completo.

## Decisión

1. **El catálogo global es la única fuente de la búsqueda.** Cercanos, por zona y sugerencias leen solo el esquema global: `complex_catalog`, `location_city` y `location_zone`, y solo columnas públicas. Detalle, canchas, fotos y disponibilidad se leen solo en el esquema del complejo resuelto por subdominio.
2. **Excepción justificada a «Nunca mezclar datos de distintos complejos en una consulta».** La búsqueda lee la fila pública de varios complejos en una consulta, con estas condiciones obligatorias:
   - Toca solo tablas del esquema global y solo columnas públicas (D15).
   - No lee ni escribe ningún esquema de tenant. El catálogo lo escribe solo el sincronizador, que recibe el `tenantId` en el evento y escribe solo en el esquema global.
   - La validación de ciudad y zona al guardar el perfil lee solo las tablas de referencia de ubicaciones, que no contienen datos de complejos.
   - La ubicación del jugador no se guarda ni se registra en logs ni en auditoría (D11).
   - Prueba obligatoria en PLATODO-141: la consulta de búsqueda solo referencia tablas del esquema global.
3. **Eventos (Spring Events, API pública del módulo que publica):**

   | Evento | Módulo | Paquete | Entrega | Carga |
   |---|---|---|---|---|
   | `PublicProfileChanged` (nuevo) | Complejos y canchas | `complexes.domain.event` | `@TransactionalEventListener(phase = AFTER_COMMIT)` | `tenantId`, `subdomain`, `name`, `address`, `location` (latitud y longitud), `cityId`, `zoneId`, `hourlyPrices` (mínimo y máximo en centavos de USD por hora), `coverPhotoUrl`, `complete`, `occurredAt` |
   | `TenantStatusChanged` (existente, sin cambios) | Tenancy | `tenancy.domain.event` | Síncrono, en la transacción del cambio (ADR-014) | `tenantId`, `status`, `purgeDueAt`, `occurredAt` |

   - `PublicProfileChanged` se publica dentro de la transacción del esquema del tenant y se consume después del commit: el catálogo vive en otra transacción (unidad de persistencia global), así que nunca refleja un cambio revertido. Es una foto completa: entregarlo dos veces deja la misma fila (upsert idempotente por `tenant_id`). Si el sincronizador falla, registra el error y reintenta; no revierte la escritura del complejo. La reconciliación completa por tenant queda como deuda técnica.
   - `TenantStatusChanged` **no se redefine**: el diseño pedía `tenantId, activo`, y el record existente ya lo cubre (`activo` es `status == ACTIVE`). Se mantiene su entrega síncrona de ADR-014, más estricta que `AFTER_COMMIT`: un complejo suspendido desaparece de la búsqueda en el mismo commit que lo bloquea. Cambiarlo rompería ese contrato y a sus otros consumidores (Acceso de soporte).
   - `visible = activo y completo`, calculado al escribir la fila. `complete` lo calcula Complejos y canchas (D13); el record rechaza un `complete = true` sin nombre, dirección, punto, zona y foto de portada.
   - Los nombres de ciudad y zona no viajan en el evento: se leen con join en el esquema global (D21).
4. **Nombres en el código.** El diseño de la épica usa nombres en español; el código, las rutas y la OpenAPI van en inglés (reglas del proyecto) y siguen la convención de los contratos existentes (`/api/v1`, rutas en inglés). Correspondencia:

   | Diseño (v5) | Contrato o código |
   |---|---|
   | `contracts/complejos-publicos.openapi.yaml` | `contracts/public-complexes.openapi.yaml` |
   | `contracts/ubicaciones.openapi.yaml` | `contracts/locations.openapi.yaml` |
   | `GET /api/publico/complejos/cercanos` (lat, lon, pagina, tamano) | `GET /api/v1/public/complexes/nearby` (`lat`, `lon`, `page`, `size`) |
   | `GET /api/publico/complejos/zona` | `GET /api/v1/public/complexes/by-zone` (`zoneId`) |
   | `GET /api/publico/ubicaciones/zonas/sugerencias` | `GET /api/v1/public/locations/zones/suggestions` (`text`) |
   | `GET /api/publico/ubicaciones/ciudades` y `…/ciudades/{ciudadId}/zonas` | `GET /api/v1/public/locations/cities` y `…/cities/{cityId}/zones` |
   | `GET /api/publico/complejo`, `…/complejo/fotos/{id}` | `GET /api/v1/public/complex`, `…/public/complex/photos/{photoId}` (host del complejo) |
   | `GET /api/publico/canchas/{canchaId}/disponibilidad` (fecha) | `GET /api/v1/public/courts/{courtId}/availability` (`date`) |
   | `/api/perfil-publico`, `/api/perfil-publico/fotos…` | `/api/v1/public-profile`, `/api/v1/public-profile/photos…` |
   | `/api/backoffice/ubicaciones/ciudades`, `…/zonas` | `/api/v1/locations/cities`, `/api/v1/locations/zones` (host de la api, igual que el resto del backoffice) |
   | radioKm, ampliado, precioMinimo, precioMaximo, fotoPortadaUrl, distanciaKm | `radiusKm`, `radiusExpanded`, `minPricePerHourCents`, `maxPricePerHourCents`, `coverPhotoUrl`, `distanceKm` |
   | estado LIBRE u OCUPADA; tipo URBANA o RURAL | `FREE` u `OCCUPIED`; `URBAN` o `RURAL` |
   | ubicacion_ciudad, ubicacion_zona, complejo_catalogo | `location_city`, `location_zone`, `complex_catalog` (ya existe; PLATODO-140 le agrega columnas) |
   | complejo_perfil, complejo_foto | `complex_profile`, `complex_photo` (esquema del tenant) |
   | Permiso «catálogo de ubicaciones» | Capacidad `LOCATION_CATALOG_MANAGE` (ADR-017): siempre del `SUPER_ADMIN`, delegable al `OPERATOR` |

5. **Detalles que fija el contrato** (el diseño los dejaba abiertos y no cambian el alcance):
   - Paginación base 0 (`page`), 20 por defecto y 50 como máximo (`size`).
   - Perfil público: lo leen `OWNER` y `ADMIN`; lo editan solo `OWNER` (D16, «personal con permiso de consulta» = `ADMIN`). `STAFF` recibe `403`.
   - Barrio (`neighborhood`): texto libre opcional, hasta 80 caracteres, solo para mostrar (respuesta del Equipo Kuador). No se usa para buscar.
   - Fotos: más de 5 MB responde `413 PHOTO_TOO_LARGE`; tipo no permitido, `422 PHOTO_TYPE_NOT_ALLOWED`; la sexta, `422 PHOTO_LIMIT_REACHED`; borrar la única, `422 PHOTO_MINIMUM_REQUIRED`. El texto en español de cada código está en `ProblemCode` del contrato, como en el resto de los contratos (el cliente traduce el `code`).
   - Disponibilidad de una fecha pasada: lista vacía (no se ofrecen franjas ya iniciadas).
   - Sugerencias: primero las que empiezan por el texto, luego las que lo contienen.

## Decisiones de la épica (D1 a D24)

Registradas aquí desde «Diseño de la solución» v5 de PLATODO-97, con la alternativa descartada.

- **D1.** El catálogo global es la fuente de la búsqueda (este ADR, con la excepción). Descartada: consultar cada tenant (N consultas por búsqueda).
- **D2.** Sincronización por eventos después del commit con upsert idempotente (ADR-007). Descartada: escritura directa de Complejos y canchas en el catálogo, que acopla módulos.
- **D3.** Distancia con filtro de caja sobre el índice y haversine en SQL. Descartada: PostGIS, una extensión nueva que no hace falta para 15 km.
- **D4.** Radio: 10 km y, si hay menos de 10 resultados, 15 km; la respuesta indica si se amplió. Descartada: traer todo y filtrar en la app.
- **D5.** Paginación offset y limit, 20 por defecto y 50 como máximo. Descartada: paginación por clave, sin volumen que la justifique.
- **D6.** Sugerencias de zona con búsqueda normalizada (minúsculas y sin tildes, calculada en Java), solo zonas activas con complejos visibles, desde 2 caracteres y máximo 8. Descartadas: la extensión `unaccent` (depende de la instancia) y el texto libre sin catálogo.
- **D7.** Disponibilidad leída en tiempo real desde las reservas del tenant. Descartada: tabla agregada, con riesgo de desincronización.
- **D8.** Endpoints de complejo por subdominio (ADR-002); catálogo y ubicaciones en el host de la api. Descartada: enviar un id de complejo en la consulta.
- **D9.** Fotos con el puerto de almacenamiento de fotos y un adaptador de volumen. Descartada: guardar los bytes en PostgreSQL.
- **D10.** Mapa en `app` con Leaflet; teselas de MapTiler Cloud en producción (clave en variables de entorno), OpenStreetMap solo en desarrollo, atribución visible; `movil` sin mapa en esta épica. Descartada: OpenStreetMap en producción, por su política de uso.
- **D11.** La ubicación del jugador se usa en la consulta y no se guarda ni se registra. Descartada: historial de búsquedas.
- **D12.** Ciudad y zona en listas encadenadas desde un catálogo de Ecuador; el punto guarda solo latitud y longitud. Descartadas: geocodificación inversa y campos de texto libre.
- **D13.** Complejo completo: nombre, dirección, punto, zona y al menos una foto. Descartada: exigir solo nombre y punto.
- **D14.** Franja de 60 minutos y zona horaria `America/Guayaquil` por defecto, configurables por complejo. Descartada: duración fija en el código.
- **D15.** El catálogo guarda solo columnas públicas.
- **D16.** Perfil: el propietario lee y edita; el personal con permiso de consulta lee; sin permiso, la sección no aparece. Descartada: que todo el personal edite.
- **D17.** Geocodificación inversa fuera del MVP; el costo de MapTiler se limita a las teselas (plan Flex).
- **D18.** La disponibilidad pública vive en `public-complexes`; el endpoint autenticado de bookings no cambia. Descartada: quitar la sesión a bookings.
- **D19.** Kuador administra el catálogo de ubicaciones desde `backoffice` (pantalla nueva). Descartada: cambios solo por migración o script.
- **D20.** Ciudades y zonas se desactivan, nunca se eliminan. Descartada: borrado físico.
- **D21.** Los nombres de ciudad y zona no se copian al catálogo: se leen con join en el esquema global. Descartada: nombres desnormalizados propagados por eventos.
- **D22.** Parroquias rurales incluidas. Descartada: solo urbanas.
- **D23.** Permiso nuevo para el catálogo de ubicaciones, asignado a usuarios globales de Kuador (capacidad `LOCATION_CATALOG_MANAGE`). Descartada: reutilizar un rol general.
- **D24.** Fuente de cantones y parroquias: división político-administrativa (DPA) del INEC, con código DPA, cargada por migración en PLATODO-140 y mantenida desde `backoffice`. Descartadas: un catálogo armado a mano sin referencia oficial y la extracción automática de un sitio sin archivo versionado. [POR DEFINIR: URL exacta y versión del archivo DPA; la confirma PLATODO-140].

## Alternativas descartadas

- **Consultar cada esquema de tenant y unir en memoria:** N consultas por búsqueda, no escala y toca esquemas que no hacen falta.
- **Guardar la ubicación en cada tenant y consultarla:** el mismo problema.
- **Redefinir `TenantStatusChanged` como `{tenantId, activo}` con entrega `AFTER_COMMIT`:** rompería ADR-014 (el catálogo podría mostrar un complejo ya bloqueado) y a sus consumidores actuales.

## Consecuencias

- Consistencia eventual del perfil: el catálogo puede tardar en reflejar un cambio. `GET /public-profile` calcula `visibleInSearch` desde el propio perfil para no depender del catálogo.
- Un fallo del sincronizador después del commit deja el catálogo desactualizado hasta el reintento. Reconciliación por tenant: deuda técnica.
- La épica de alta de canchas debe publicar `PublicProfileChanged` al cambiar precios o canchas; si no, el catálogo muestra precios viejos.
- Los endpoints públicos sin sesión pueden sufrir abuso. [POR DEFINIR: límites de tasa, los fija el arquitecto en una tarea posterior].
- Condiciones antes de integrar (del diseño): aprobación de esta excepción antes de PLATODO-140; Flyway ya es la herramienta de migraciones (ADR-009); catálogo DPA real antes de la integración (PLATODO-149); capacidad `LOCATION_CATALOG_MANAGE` creada antes de la integración.
