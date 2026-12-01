# PLATODO-146 · Cambios para documentos compartidos

## docs/architecture.md

En la fila `movil` de la tabla de piezas (organización de capas), sumar lo que aplica esta tarea:

- `lib/features/complex_detail`: detalle público del complejo (M3) y horarios sin sesión (M4). El puerto `PublicComplexApi` habla con un solo complejo (el de su subdominio); el flujo crea un juego nuevo de apis cada vez que se abre un complejo (`ComplexApis`), así nunca se muestran datos del complejo anterior. Hoy solo existe el mock del contrato (`InMemoryPublicComplexApi`); el adaptador HTTP llega con PLATODO-149.
- `lib/features/player_account`: el puerto `PlayerSession` (¿hay sesión?) y una única entrada `OpenAccount` para «Iniciar sesión» y «Crear cuenta», hasta que la épica de cuentas de jugador traiga sus pantallas.
- La pantalla de reserva de una cancha recibe de dónde salen sus franjas por una estrategia (`CourtSchedule`): la ocupación del jugador con sesión (`OccupancyCourtSchedule`) o la disponibilidad pública (`PublicCourtSchedule`).
- La disponibilidad pública responde una fecha por solicitud: la vista semanal hace 7 solicitudes y la mensual hasta 31, en paralelo. Con el límite propuesto en PLATODO-144 (300 por minuto por cliente) alcanza; si el límite baja, conviene un `GET /public/courts/{courtId}/availability?from=&to=` en el contrato.

## DESIGN.md

Cuando una persona apruebe los componentes de la v4, anotar que en `movil` ya existen:

- **Galería de fotos** (`lib/shared/ui/app_photo_gallery.dart`): 16:9, botones «Foto anterior» y «Foto siguiente» de 44 × 44 sobre `surface` con borde `fg-muted` (deshabilitados en los extremos), contador «1/3» sobre fondo sólido, sin avance automático, marcador de imagen si una foto falla y anuncio «Foto {n} de {total} de {complejo}» al cambiar. Con movimiento reducido cambia sin animación.
- **Aviso, tono información** (`lib/shared/ui/app_notice.dart`): `primary` con icono «i», como pide la v3. Lo usan la hoja «Cuenta para reservar» (M5), «No quedan horarios libres este día.» y «Este complejo todavía no tiene canchas disponibles.».
