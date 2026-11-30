# Cambios de despliegue · PLATODO-144

Infraestructura de la épica PLATODO-97 (búsqueda de canchas): límite de tasa de los endpoints públicos en el proxy,
volumen persistente para las fotos de los complejos y clave de MapTiler. El dominio comodín (PLATODO-55) y los
subdominios reservados (ADR-012) ya existían y no cambian.

## Infraestructura

- **Proxy (Caddy 2.11.9):** la imagen suma el módulo `github.com/mholt/caddy-ratelimit`, fijado a un commit en
  `infra/proxy/Dockerfile`. Limita por dirección del cliente las rutas públicas sin sesión (`/api/publico/*`,
  `/api/v1/public/*`) en todos los hosts; al superar el límite responde `429` con `Retry-After`. Detalle en
  `infra/proxy/README.md`.
- **Local:** `infra/local/compose.yaml` ya no usa la imagen de Caddy tal cual: construye el destino `local` del
  `Dockerfile` en el primer arranque (necesita red).
- **Dominio comodín y TLS:** sin cambios. Los endpoints nuevos usan hosts que ya se enrutan: los del complejo en
  `{sub}.<raíz>/api/**` y los de búsqueda y ubicaciones en `api.<raíz>`. No hay hosts nuevos.
- **Subdominios reservados:** sin cambios. La lista vigente es la de ADR-012 (`tenancy.subdomains.reserved`,
  variable `TENANCY_SUBDOMAINS_RESERVED`); se amplía por variable, sin desplegar código. Esta épica no agrega
  ninguno.

## Dependencias

| Servicio | Para qué | Cómo se levanta | Datos que guarda |
|---|---|---|---|
| Volumen `platodo-photos` | Fotos de los complejos (`{tenantId}/{uuid}.{ext}`), que escribe y sirve la api (PLATODO-143) | Volumen de Docker montado en la api en `/var/lib/platodo/photos` | Las fotos. Respaldo: [POR DEFINIR: destino y frecuencia] |
| MapTiler Cloud (plan Flex, decisión del equipo) | Teselas del mapa de `app` fuera de desarrollo | Servicio externo; la cuenta la crea una persona de Kuador | Nada nuestro |

- El volumen ata la api a **una sola instancia**: con varias, cada una vería fotos distintas (deuda anotada en el
  diseño de la épica: pasar a almacenamiento de objetos con el mismo puerto).
- Borrar el volumen borra las fotos de todos los complejos. No se borra al volver a desplegar la api.

## Variables y secretos

Solo nombres. Los valores se cargan en la plataforma de despliegue.

| Nombre | Pieza | Entornos | Secreto | Notas |
|---|---|---|---|---|
| `PLAYTODOO_PHOTOS_STORAGE_PATH` | api | pruebas, producción | no | Ruta del volumen dentro del contenedor: `/var/lib/platodo/photos`. Nombre acordado para el adaptador de volumen de PLATODO-143 (propiedad `playtodoo.photos.storage-path`) |
| `VITE_MAPTILER_API_KEY` | app (build) | pruebas, producción | **sí** (no va al repositorio) | Nombre acordado para PLATODO-147. Queda dentro del JavaScript público, como todo `VITE_`: la protección real es restringirla en MapTiler por «Allowed HTTP origin» al dominio del entorno. Una clave por entorno. En desarrollo no se define (OpenStreetMap) |
| `PLATODO_PUBLIC_RATE_LIMIT_EVENTS` | proxy | producción (opcional) | no | Solicitudes por cliente y ventana. Por defecto `300` |
| `PLATODO_PUBLIC_RATE_LIMIT_WINDOW` | proxy | producción (opcional) | no | Ventana. Por defecto `1m` |

## Límites de tasa (propuesta para el arquitecto)

El diseño de la épica dejó los valores [POR DEFINIR]. Propuesta aplicada por defecto, configurable sin tocar código:

| Qué | Valor | Por qué |
|---|---|---|
| Rutas | Las públicas sin sesión: búsqueda, sugerencias, ubicaciones, perfil, fotos y disponibilidad | Son las únicas sin sesión que agrega la épica |
| Clave | Dirección del cliente (IPv6 agrupado por `/64`) | No hay sesión con la que identificar al jugador |
| Límite | 300 solicitudes por minuto | Una página de 20 resultados son 21 solicitudes (lista y 20 portadas); varios jugadores pueden compartir la dirección de su operadora móvil |

- El contador vive en la memoria del proxy: se reinicia con él y vale mientras haya un solo proxy.
- Las rutas del matcher deben coincidir con el contrato de PLATODO-139, que aún no está en `develop`: están el
  prefijo del diseño aprobado y el versionado. Se confirma en la integración (PLATODO-149).
- **Pruebas no tiene límite de tasa:** allí el borde es el Traefik de Dokploy, no este proxy. Queda pendiente un
  middleware `rateLimit` de Traefik con los mismos valores. [POR VALIDAR en el VPS]

## CI/CD

`.github/workflows/proxy.yml` ahora también comprueba el límite de tasa en la prueba de humo, construye la imagen
desplegada y adapta su `Caddyfile` con valores de relleno. Sigue sin secretos.

## Qué hacer al desplegar

- **Local:** `docker compose -f infra/local/compose.yaml up -d --wait --build` (la primera vez construye la imagen
  del proxy). Las fotos quedan en la carpeta local que defina la api.
- **Pruebas (develop, Dokploy), antes de fusionar PLATODO-143 y PLATODO-147:**
  1. Servicio `api` → `Advanced` → `Volumes` → agregar un `Volume Mount`: `Volume Name` `platodo-photos`,
     `Mount Path` `/var/lib/platodo/photos`.
  2. `api` → `Environment`: `PLAYTODOO_PHOTOS_STORAGE_PATH=/var/lib/platodo/photos`. `Deploy`.
  3. Mantener la api en una réplica.
  4. Crear la cuenta de MapTiler y una clave para pruebas, restringida por «Allowed HTTP origin» al dominio de
     pruebas [POR VALIDAR: sintaxis del comodín de subdominios en MapTiler]. Cargarla en `app` → `Environment` como
     `VITE_MAPTILER_API_KEY` y `Deploy` (es de build: cambiarla exige reconstruir).
  5. Cada complejo nuevo sigue necesitando sus dos dominios (sección 5.6 del manual) o la variante con comodín
     (anexo A, que exige el token del proveedor DNS [POR DEFINIR]).
  6. Verificar (abajo).
- **Producción (main):** construir la imagen del proxy con el `Dockerfile` nuevo y desplegarla; montar el volumen
  en la api; cargar las variables y una clave de MapTiler propia de producción. **Solo con aprobación de una
  persona** y después de verificarlo en pruebas. Este PR no toca ningún entorno.

## Verificación

| # | Criterio | Comprobación | Esperado |
|---|---|---|---|
| 1 | Subdominio nuevo resuelve su complejo | Dar de alta un complejo ficticio y `curl -i https://<sub>.<raíz>/api/v1/tenant` | `200` con sus datos |
| 2 | Subdominio reservado no crea tenant | `curl -i https://api.<raíz>/api/v1/subdomains/www/availability` y alta de un complejo con `www` | `"reason": "RESERVED"` y `422 SUBDOMAIN_RESERVED` |
| 3 | El volumen persiste | Terminal de la api: `echo ok > /var/lib/platodo/photos/check.txt`; `Deploy`; `cat` del mismo archivo; borrarlo | `ok` después de volver a desplegar. [POR VALIDAR: que el usuario del contenedor pueda escribir en el volumen] |
| 4 | El volumen sirve un archivo | Con PLATODO-143 desplegada: subir una foto desde `app` y pedir su URL pública; volver a desplegar la api y pedirla otra vez | La misma imagen las dos veces |
| 5 | Límite de tasa (proxy Caddy) | `infra/proxy/test/smoke.sh`; en un entorno con este proxy, superar el límite contra una ruta pública | `429` con `Retry-After`; el resto de rutas responde normal |
| 6 | Sin secretos | `git grep -i maptiler` | Solo el nombre de la variable |

## Vuelta atrás

- Proxy: volver a la imagen anterior, o subir `PLATODO_PUBLIC_RATE_LIMIT_EVENTS` si el límite molesta a usuarios
  reales. En local, revertir el PR.
- Volumen: quitar el `Volume Mount` y la variable. El volumen y sus fotos siguen en el servidor hasta borrarlos a
  mano.
- MapTiler: quitar la variable y reconstruir `app`; revocar la clave en MapTiler si se filtró.
