# Evidencia · PLATODO-149 · Integración de movil, app y backoffice con la api real

Épica PLATODO-97. Fecha: 2026-12-01. Entorno local por subdominios (`*.localhost:41000`) con la api real, PostgreSQL 18
y el proxy Caddy del repo (`infra/proxy/routes.caddy`), sin mocks. Docker no estaba disponible en la máquina: PostgreSQL
y Caddy corrieron fuera de Docker (los scripts aceptan `PLATODO_PSQL` para eso).

## Implementado

- **movil:** adaptadores HTTP `HttpPublicCatalog` (cercanos, por zona, sugerencias; host global) y
  `HttpPublicComplexApi` (detalle y disponibilidad; host del complejo) sobre un cliente común `JsonHttpClient`, que
  también usa `HttpTenantApi`. «Cerca de ti» es el inicio real de la app (`PlayerSearch.live()`); los mocks quedan solo
  en el menú de depuración. Sin sesión de jugador, «Reservar cancha» siempre pide cuenta (M5). Permiso `INTERNET` en
  compilaciones de lanzamiento de Android.
- **app:** inicio de sesión del personal (`/sign-in`), navegación mínima y «Perfil público» con ruta real
  (`/public-profile`, `/public-profile/photos`) sobre la api: token bearer (antes mandaba cookies, que la api no lee),
  rol `OWNER` edita, `ADMIN` lee, `STAFF` no ve la sección (D16); si la api rechaza el token, pide entrar otra vez.
  Las listas de ciudad y zona se leen del host global.
- **backoffice:** sin cambios de código: «Ubicaciones» ya hablaba con la api en `npm run start:api`; se verificó contra
  el catálogo real.
- **api:** CORS de `GET /api/v1/public/**` abierto a cualquier origen sin credenciales (la web del complejo lee las
  listas del host global). **Proxy:** envía `X-Forwarded-Port`; sin eso el inicio de sesión de `app` en el navegador
  fallaba con `403 Invalid CORS request` fuera del puerto por defecto.
- Prueba intermitente de PLATODO-147 corregida (`PublicProfilePage.test.tsx`: el mapa se crea en un efecto; la prueba
  ahora espera `map.created()`). Falló 1 de 12 corridas antes; 0 de 6 después.

## Verificado

| Pieza | Comprobación | Resultado |
|---|---|---|
| api | `./mvnw -B test` (unitarias y de arquitectura) | 553 en verde, incluida `BackofficeCorsTest` |
| api | `./mvnw -B verify` (integración con Testcontainers) | **No corrió**: Docker no responde en esta máquina |
| app | `pnpm lint`, `pnpm typecheck`, `pnpm test`, `pnpm build` | En verde; 32 archivos, 309 pruebas |
| backoffice | `npm test -- --watch=false`, `npm run build` | 421 pruebas en verde; compila |
| movil | `flutter analyze`, `flutter test` | Sin problemas; 287 pruebas en verde |
| movil | `integration_test/search_walkthrough_test.dart` en simulador iPhone 17 (iOS 26.3) contra la api real | En verde: M1, M3 y M2 |
| api real | `infra/local/e2e/search-walkthrough.sh` | 46 de 46 pasos ([recorrido-api.md](recorrido-api.md)) |
| navegador | `infra/local/e2e/search-browser-walkthrough.sh` (Chromium) | 10 de 10 pasos, sin errores de red, CORS, 5xx ni consola ([recorrido-navegador.md](recorrido-navegador.md)) |
| catálogo | Carga real del INEC (V15) | 223 ciudades activas; Quito con parroquias urbanas y rurales (condición 11) |

## Los 20 criterios de la épica

| # | Criterio | Evidencia de extremo a extremo | Estado |
|---|---|---|---|
| 1 | Cercanos por distancia, solo del catálogo global | recorrido-api paso 22; `movil-m1-cercanos-api.png` | Cumple |
| 2 | Menos de 10 a 10 km → 15 km, nunca más, con aviso | pasos 22–23; aviso «Ampliamos la búsqueda hasta 15 km.» en M1 | Cumple |
| 3 | Suspendido no aparece | pasos 36–38 y 42 | Cumple |
| 4 | Sin ubicación: sugerencias del catálogo y complejos de la zona | pasos 27, 29; `movil-m2-sugerencias-api.png`, `movil-m2-resultados-api.png` | Cumple |
| 5 | Sin coincidencias: «No hay sugerencias», sin texto libre | paso 28; `movil-m2-sin-sugerencias-api.png` | Cumple |
| 6 | Tarjeta: nombre, dirección, rango de precios, foto y distancia solo en cercanos | pasos 24–26, 29 | Cumple salvo el precio: **pendiente** (sin módulo de canchas la api no da precio y la tarjeta dice «Precio no disponible») |
| 7 | Un solo precio si todas las canchas cuestan igual | — | **Pendiente**: sin canchas (cubierto con mocks en PLATODO-145) |
| 8 | Punto, ciudad y zona del propietario, sin geocodificación inversa | pasos 12–13 y 45; navegador paso 5; `*-app-5-datos-guardados.png` | Cumple |
| 9 | Incompleto no aparece y app dice qué falta | pasos 11, 14–15; navegador pasos 4 y 6 | Cumple |
| 10 | 0 o más de 5 fotos se impide | pasos 16–18; navegador paso 6 | Cumple |
| 11 | Archivo no válido por firma o de más de 5 MB se rechaza | pasos 19–21 | Cumple |
| 12 | Sin sesión: canchas, precio por hora y franjas de 60 min del complejo | pasos 39–40; `movil-m3-detalle-api.png` | Detalle sin sesión cumple; canchas, precio y franjas **pendientes** (sin canchas la api responde lista vacía y `COURT_NOT_FOUND`, paso 41) |
| 13 | Sin registro, «Reservar cancha» pide cuenta | Sin canchas no se llega a M4 con la api; cubierto con mocks (PLATODO-146) y `player_search_test.dart` | **Pendiente** de extremo a extremo |
| 14 | Franja reservada o bloqueada: Ocupado, no seleccionable | — | **Pendiente**: sin canchas |
| 15 | Crear o cancelar una reserva se refleja | — | **Pendiente**: sin canchas |
| 16 | Cambio del propietario llega a la búsqueda | paso 30 | Cumple |
| 17 | Aislamiento entre complejos | pasos 43–44 (foto de A en B → 404; sesión de A en B → 401); pruebas de aislamiento de la api | Cumple |
| 18 | Estados vacíos y «Reintentar» | M3 «Este complejo todavía no tiene canchas disponibles.» contra la api; los demás estados, con mocks | Cumple |
| 19 | Kuador agrega, renombra o desactiva y app lo ve de inmediato | pasos 4–8, 31–32; navegador pasos 8–10 | Cumple (incluye la función «catálogo de ubicaciones», condición 7) |
| 20 | No se elimina, solo se desactiva; los complejos conservan su ubicación | pasos 9, 33–35 | Cumple |

## Pendiente

- **Módulo de canchas (condición 4 del diseño):** la api usa `UnconfiguredPublicCourts`: ningún complejo tiene canchas,
  precio ni horario. Los criterios 6 (precio), 7, 12 (canchas y franjas), 13, 14 y 15 no se pueden verificar de
  extremo a extremo hasta la épica de alta de canchas; con mocks ya están cubiertos por PLATODO-145 y PLATODO-146.
- **Sesión del jugador:** hasta la épica de cuentas, `movil` nunca tiene sesión; «Iniciar sesión» y «Crear cuenta»
  llevan a la pantalla de espera existente.
- **Pruebas de integración de la api** (`./mvnw -B verify`) y `infra/proxy/test/smoke.sh`: necesitan Docker; correrlas
  en CI.
- **MapTiler en producción:** las capturas usan OpenStreetMap (desarrollo). Validar la URL de teselas con la clave real
  (pendiente heredado de PLATODO-147).
- Componentes v4 de la Identidad visual: siguen por aprobar (condición 5).

## Capturas

- `app` (prefijos `escritorio-` y `movil-`): `app-1-inicio`, `app-2-iniciar-sesion`, `app-3-credenciales-incorrectas`,
  `app-4-perfil-incompleto`, `app-5-datos-guardados`, `app-6-fotos-guardadas`.
- `backoffice`: `backoffice-1-ciudades`, `backoffice-2-zonas-quito`.
- `movil` contra la api (simulador iOS): `movil-m1-cercanos-api`, `movil-m3-detalle-api`,
  `movil-m2-sin-sugerencias-api`, `movil-m2-sugerencias-api`, `movil-m2-resultados-api`. Las fotos son el PNG de 1 × 1
  del recorrido, estirado.

## Cómo repetirlo

Ver `infra/local/e2e/README.md`, sección «Search of complexes (PLATODO-97)».
