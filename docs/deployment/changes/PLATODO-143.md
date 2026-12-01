# Cambios de despliegue · PLATODO-143

Perfil público del complejo y fotos. La api empieza a escribir y servir fotos desde el volumen que preparó PLATODO-144.

## Variables y secretos

Solo nombres. No hay secretos nuevos.

| Nombre | Pieza | Entornos | Secreto | Notas |
|---|---|---|---|---|
| `PLAYTODOO_PHOTOS_STORAGE_PATH` | api | pruebas, producción | no | Ya documentada en PLATODO-144. **Obligatoria** desde esta tarjeta: `/var/lib/platodo/photos` (el volumen `platodo-photos`). Sin ella, la api usa `${java.io.tmpdir}/platodo-photos`, que solo sirve en una estación de trabajo y se pierde al recrear el contenedor |

## Base de datos

- Migración de tenant `V3__create_complex_profile_and_photo.sql`: crea `complex_profile` y `complex_photo` en el esquema de cada complejo. Se aplica sola al arrancar la api (migraciones por tenant, ADR-009). No modifica datos existentes.

## Límites de subida

- La api acepta cuerpos multipart de hasta 10 MB (`spring.servlet.multipart.*`, fijado en `application.properties`) y rechaza ella misma toda foto de más de 5 MB con `413 PHOTO_TOO_LARGE`. Si el proxy limita el tamaño del cuerpo, debe permitir al menos 6 MB en `/api/v1/public-profile/photos` del host de cada complejo.

## Qué hacer al desplegar

- **Pruebas (develop, Dokploy):** comprobar que el `Volume Mount` `platodo-photos` y `PLAYTODOO_PHOTOS_STORAGE_PATH` de PLATODO-144 estén cargados antes de desplegar; mantener una sola réplica de la api.
- **Producción (main):** igual que en pruebas, solo con aprobación de una persona.

## Verificación

| # | Comprobación | Esperado |
|---|---|---|
| 1 | Con un token de propietario, `PUT https://<sub>.<raíz>/api/v1/public-profile` con ciudad y zona del catálogo | `200` y el perfil con `missing: ["PHOTO"]` |
| 2 | `POST .../public-profile/photos` con una imagen JPG | `201`; el archivo aparece en `/var/lib/platodo/photos/<tenant id>/` |
| 3 | `GET https://<sub>.<raíz>/api/v1/public/complex/photos/<id>` antes y después de volver a desplegar la api | La misma imagen las dos veces (comprobación 4 de PLATODO-144) |
| 4 | `global.complex_catalog` del complejo | `profile_complete = true` y `cover_photo_url` con la URL de la foto |

## Vuelta atrás

- Revertir el PR. Las tablas nuevas y los archivos del volumen quedan sin uso; no afectan a otras funciones.
