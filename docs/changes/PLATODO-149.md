# Cambios a documentos compartidos · PLATODO-149

Integración de `movil`, `app` y `backoffice` con la api real (épica PLATODO-97). Evidencia:
`docs/evidence/platodo-149/README.md`.

## docs/architecture.md

En la pieza `movil`, reemplazar «Hoy solo existe el mock del contrato (`InMemoryPublicComplexApi`); el adaptador HTTP
llega con PLATODO-149» (nota de PLATODO-146) por:

- **Adaptadores HTTP** sobre `dart:io`, con un cliente común `JsonHttpClient` (`lib/shared/data/`) que no manda
  credenciales: `HttpPublicCatalog` (búsqueda y sugerencias, host global), `HttpPublicComplexApi` (detalle y
  disponibilidad, host del complejo) y `HttpTenantApi`. Las respuestas fuera del contrato nunca se adivinan: son
  falla de la búsqueda o `unexpected`.
- **Composición real** (`lib/app/player_search.dart`): «Cerca de ti» es el inicio de la app; cada complejo abierto
  crea su juego de apis atado a su subdominio. Hasta la épica de cuentas de jugador no hay sesión
  (`SignedOutPlayerSession`): «Reservar cancha» siempre pide cuenta (M5) y `AccountRequiredBookingsApi` falla en voz
  alta si alguna pantalla llegara a reservar sin sesión. Las vistas previas con mocks quedan solo en compilaciones de
  depuración, en el menú `/developer-menu`.
- **Hosts por entorno:** `--dart-define=PLAYTODOO_API_URL` (host global, por defecto `https://api.playtodoo.com/api/v1`)
  y `--dart-define=PLAYTODOO_TENANT_URL_PATTERN` (ya existía).

En la pieza `app`, agregar:

- **`src/staff-session/`** · Sesión del personal del complejo: inicio de sesión con `POST /auth/staff/login` en el host
  del complejo, token en `sessionStorage` de la pestaña (como el backoffice) y rol tomado del claim `role` solo para
  decidir qué se ofrece (la api valida el token en cada solicitud). Si la api responde `401`, la sesión termina y se
  pide entrar otra vez con aviso.
- **Navegación mínima** (`src/app/ComplexApp.tsx`, `ComplexNavigation.tsx`): «Inicio», «Perfil público» (solo
  `OWNER` y `ADMIN`, D16) e «Iniciar sesión» / «Cerrar sesión». Rutas reales: `/sign-in`, `/public-profile` y
  `/public-profile/photos`. La navegación lateral completa llega con la épica de la web del complejo.
- `src/public-profile/PublicProfileRoute.tsx` compone la sección con los adaptadores HTTP y se carga bajo demanda
  (Leaflet no entra al paquete inicial). Las listas de ciudades y zonas se leen del host global
  (`api.{dominio raíz}`, o `VITE_GLOBAL_API_URL`).
- Los adaptadores del perfil público mandan el token como `Authorization: Bearer`, nunca cookies.

En «Proxy por subdominio» (o donde se describan las cabeceras del proxy), agregar: «El proxy envía a la api
`X-Forwarded-Port`. Sin ella la api toma como propio el puerto por defecto del esquema y, en cualquier otro puerto
(el proxy local), una solicitud del navegador del mismo origen con cabecera `Origin` —como el inicio de sesión del
personal en `app`— parece de otro origen y CORS la rechaza con `403 Invalid CORS request`».

## docs/adr/ADR-011-sesiones-de-acceso-de-kuador-y-auditoria.md

En la regla de CORS («solo el origen del backoffice, además del propio host»), agregar la excepción:
«Las lecturas públicas `GET /api/v1/public/**` (búsqueda de complejos, listas de ubicaciones, detalle y
disponibilidad públicos) admiten cualquier origen, sin credenciales, porque no piden sesión y solo devuelven datos
públicos: así la web de un complejo, en su subdominio, lee las listas de ubicaciones del host global (PLATODO-149).
El resto de la api sigue admitiendo solo el origen del backoffice». La misma nota va en la descripción de CORS de
`contracts/tenancy.openapi.yaml` cuando se toque ese contrato.

## AGENTS.md

En «Comandos del proyecto», reemplazar `# [POR DEFINIR: comandos de compilación y prueba de Flutter]` (condición 8 del
diseño de PLATODO-97) por los que ya usa el CI de `movil` (`.github/workflows/movil.yml`):

```bash
# movil (movil/) · jugadores
flutter analyze            # análisis estático
flutter test               # probar
```

## app/README.md

En la tabla «Structure», agregar:

```
| `src/staff-session/` | Staff sign in of the complex: auth adapter, session store (sessionStorage) and sign in page |
| `src/public-profile/` | Public profile of the complex (W1 and W2) at `/public-profile`: ports, HTTP adapters, in-memory mocks, Leaflet map adapter |
```

Y una sección de variables: `VITE_GLOBAL_API_URL` (opcional; por defecto `api.{dominio raíz}` del host actual),
`VITE_PLATFORM_URL` y `VITE_MAPTILER_API_KEY` (ya existentes).

## movil/README.md

Agregar:

```
## Run against an api

flutter run --dart-define=PLAYTODOO_API_URL=http://api.localhost:8000/api/v1 \
  --dart-define=PLAYTODOO_TENANT_URL_PATTERN=http://{subdomain}.localhost:8000

Release builds start on «Cerca de ti»; debug builds start on the developer menu (design catalog and mock previews).
The player journey against the local api: `integration_test/search_walkthrough_test.dart` (infra/local/e2e/README.md).
```
