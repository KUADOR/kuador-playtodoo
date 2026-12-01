# Cambios de despliegue · PLATODO-149

Integración de `movil`, `app` y `backoffice` con la api real. No agrega servicios, puertos, dominios ni secretos.

## Proxy

- `infra/proxy/routes.caddy` envía a la api `X-Forwarded-Port` (el puerto con el que llegó la solicitud). Sin esa
  cabecera, el inicio de sesión del personal en `app` falla en cualquier puerto distinto del por defecto con
  `403 Invalid CORS request`. En pruebas y producción (443) no cambia el comportamiento, pero hay que **volver a
  desplegar el proxy** para que tome la configuración.

## Variables

| Nombre | Pieza | Entornos | Secreto | Notas |
|---|---|---|---|---|
| `VITE_GLOBAL_API_URL` | app (build) | opcional en todos | no | Host global de la api para las listas de ciudades y zonas. Sin ella, `app` usa `api.{dominio raíz}` del host del complejo, que es lo correcto si la api global vive ahí |
| `VITE_MAPTILER_API_KEY` | app (build) | pruebas, producción | sí (no va al repositorio) | Ya acordada (PLATODO-144, PLATODO-147). Desde este PR «Perfil público» tiene ruta real: **cargarla antes de construir `app`** fuera de desarrollo; sin ella el mapa usa OpenStreetMap, que no vale para producción |
| `PLAYTODOO_API_URL` | movil (`--dart-define`) | pruebas | no | Host global de la api. Por defecto `https://api.playtodoo.com/api/v1` (producción) |
| `PLAYTODOO_TENANT_URL_PATTERN` | movil (`--dart-define`) | pruebas | no | Ya existía. Por defecto `https://{subdomain}.playtodoo.com` |

## api

- CORS: `GET /api/v1/public/**` admite cualquier origen sin credenciales. No hay variable nueva;
  `PLAYTODOO_CORS_BACKOFFICE_ORIGIN` sigue igual para el resto de la api.

## movil

- `android/app/src/main/AndroidManifest.xml` pide `INTERNET`: antes solo lo tenían las compilaciones de depuración y
  de perfil, así que una compilación de lanzamiento no habría podido hablar con la api.

## Qué hacer al desplegar

- **Local:** nada obligatorio; con el proxy de `infra/local` actualizado, el inicio de sesión de `app` funciona por
  `http://{sub}.localhost:8000/sign-in`.
- **Pruebas y producción:** volver a desplegar el proxy; cargar `VITE_MAPTILER_API_KEY` y reconstruir `app`;
  reconstruir la api. Para `movil` de pruebas, compilar con los dos `--dart-define` de la tabla.
