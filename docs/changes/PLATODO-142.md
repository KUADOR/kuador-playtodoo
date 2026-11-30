# Cambios a documentos compartidos · PLATODO-142

Detalle, canchas y disponibilidad por tenant (épica PLATODO-97, ADR-008). Implementa las operaciones «Public complex» de `contracts/public-complexes.openapi.yaml` (`GET /public/complex`, `GET /public/complex/photos/{photoId}` y `GET /public/courts/{courtId}/availability`) en el host del complejo y sin sesión. El contrato no cambia. No cambia el despliegue: no hay variables, servicios ni migraciones nuevas.

## docs/architecture.md

En «Módulos», fila «Complejos y canchas», columna «API pública», agregar:

```
Detalle público, fotos y disponibilidad por subdominio (`contracts/public-complexes.openapi.yaml`, etiqueta «Public complex»). Lee canchas, precio y horario por el puerto `PublicCourts` (lo implementa el módulo que da de alta las canchas), el perfil por `PublicProfiles` y las fotos por `PublicPhotos` (PLATODO-143), y la ocupación por `CourtOccupancyQuery` de Reservas. Hasta que cada módulo registre su adaptador, uno de falla cerrada no muestra canchas, perfil ni fotos y nunca inventa un horario.
```

En la misma tabla, fila «Reservas», columna «API pública», agregar: `CourtOccupancyQuery` (puerto de entrada: ocupación de una cancha sin sesión de jugador, sin titulares ni tipos).

Después del párrafo «**D4 · Ocupación sin copia en Disponibilidad**», agregar:

```
La disponibilidad pública (PLATODO-142, ADR-008 D7 y D18) también lee la ocupación de Reservas en vivo, por el puerto de entrada `CourtOccupancyQuery`, que siempre está registrado aunque las APIs de reservas estén apagadas: así una franja tomada nunca se muestra libre. Una franja es `OCCUPIED` si la solapa una reserva confirmada, un bloqueo o una pendiente no vencida; las franjas son de la duración de la cancha (60 minutos por defecto) dentro de su horario, en `America/Guayaquil` (D14), y no se ofrecen las que ya empezaron.
```

En «Catálogo de eventos» no hay cambios: esta tarea solo lee.

## Pendientes para otras tareas

- **Módulo de alta de canchas (épica previa, condición 4 del diseño):** registrar un bean de `complexes.application.port.out.PublicCourts` (canchas activas con nombre y precio por hora en centavos de USD; por fecha, duración de la franja y horario de operación con `OpeningHours`, donde `00:00` como cierre es fin del día). Mientras no exista, el detalle muestra `courts: []` y la disponibilidad responde `404 COURT_NOT_FOUND`.
- **PLATODO-143 (perfil público y fotos):** registrar beans de `PublicProfiles` (perfil guardado con los nombres de ciudad y zona ya resueltos y las fotos con la portada primero) y `PublicPhotos` (bytes y tipo detectado por firma). Mientras no existan, el detalle muestra el nombre de registro del complejo, sin ubicación ni fotos, y toda foto responde `404 PHOTO_NOT_FOUND`.
- **Tenancy (auditoría de soporte):** `TenantHostOperations` no incluye aún las operaciones de `public-complexes.openapi.yaml`; una solicitud de soporte a esas rutas se audita sin `operationId`. Conviene sumarlas cuando se amplíe `TenantHostOperationsContractTest` a ese contrato.
- **Zona horaria por complejo (D14):** hoy es `ComplexDefaults.TIME_ZONE` (`America/Guayaquil`); la tarjeta que la haga configurable la reemplaza por un dato del complejo.
