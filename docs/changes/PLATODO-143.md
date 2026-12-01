# Cambios a documentos compartidos · PLATODO-143

Perfil público del complejo y fotos (épica PLATODO-97, ADR-008). Implementa las operaciones «Public profile» de `contracts/public-complexes.openapi.yaml` (`/public-profile` y `/public-profile/photos/**`) en el host del complejo, con token de personal. El contrato no cambia. Migración de tenant `V3__create_complex_profile_and_photo.sql`.

## docs/architecture.md

En «Módulos», fila «Complejos y canchas», columna «API pública», agregar:

```
Perfil público y fotos por subdominio (`contracts/public-complexes.openapi.yaml`, etiqueta «Public profile»): el propietario (`OWNER`) edita y el administrador (`ADMIN`) solo lee; `STAFF` y Kuador no acceden. Ciudad y zona se validan con el puerto `LocationLookup` de Ubicaciones (activas y la zona de esa ciudad). Las fotos (JPG, PNG o WEBP por firma, hasta 5 MB, de 1 a 5, la primera es la portada) se guardan con el puerto `PhotoStore` (adaptador de volumen, `playtodoo.photos.storage-path`). Cada cambio publica `PublicProfileChanged` dentro de su transacción y el catálogo lo aplica después del commit. El detalle público lee el perfil y las fotos guardados; ya no hay adaptadores de falla cerrada para ellos.
```

En «Módulos», fila «Ubicaciones», columna «API pública», agregar: «Puerto `LocationLookup` (`locations.application.port.in`) para que otros módulos comprueben y nombren una ciudad y una de sus zonas.»

En «Esquema de cada complejo» (línea 177), agregar a las tablas: `complex_profile` (una fila: nombre, dirección, barrio opcional, latitud y longitud `numeric(9,6)`, `city_id` y `zone_id` del catálogo global sin llave foránea entre esquemas) y `complex_photo` (id, tipo, posición de 1 a 5 única al commit; los bytes viven en el volumen como `{tenant id}/{id}.{extensión}`).

En «Catálogo de eventos», párrafo de la épica PLATODO-97, agregar:

```
`PublicProfileChanged` lo publica Complejos y canchas al guardar el perfil y al subir, borrar, reordenar o cambiar la portada de una foto, con el snapshot completo (perfil, URL pública de la portada en el host del complejo y rango de precios de las canchas activas). Al purgar un complejo (`TenantPurged`), sus fotos del volumen se borran después del commit de la purga.
```
