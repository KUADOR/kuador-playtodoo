# Evidencia · PLATODO-146 · movil: detalle del complejo, horarios y cuenta para reservar

Pantallas M3, M4 y M5 de «Pantallas · PLATODO-97» contra el mock del contrato (`contracts/public-complexes.openapi.yaml`), con la galería de fotos de la Identidad visual v4.

## Cómo verificar

```bash
cd movil
flutter pub get
flutter analyze      # sin problemas
flutter test         # 206 pruebas en verde
```

En un emulador (solo en debug): `flutter run` → «Ver un complejo con datos de prueba». Ahí se elige un escenario (complejo normal, día lleno, sin canchas, no disponible, sin conexión). Sin sesión, «Reservar cancha» abre «Cuenta para reservar»; «Entrar con una cuenta de prueba» simula volver con sesión.

Las capturas salen de una compilación web temporal de esa misma vista previa (fuera del repo), con Playwright en 390 × 844 (móvil) y 1280 × 800 (escritorio). Las fotos de ejemplo del contrato no existen: se ve el marcador de imagen, que es el estado «foto que no carga».

## Criterios (Diseño de la solución v5) y dónde se prueban

| # | Criterio | Prueba |
|---|---|---|
| 12 | Sin sesión, el detalle muestra canchas, precio por hora en USD y horarios libres de 60 minutos, consultados solo en el esquema de ese complejo | `complex_detail_flow_test.dart` «criterion 12…» (también comprueba que solo se pidió la cancha de ese complejo); `complex_detail_screen_test.dart` «without a session it shows photos, name, address, the price range and every court…»; `public_court_schedule_test.dart`. Capturas `*-m3-detalle.png`, `*-m4-horarios.png` |
| 13 | Sin registro, «Reservar cancha» pide registrarse o iniciar sesión y no crea ni retiene reserva | «criterion 13…» (3 pruebas: «Ahora no» conserva la selección y no hay reserva nueva; las dos acciones van a la única entrada de cuenta y, de vuelta con sesión, hay que tocar «Reservar cancha» otra vez; si la franja se ocupó, se quita la selección con aviso). Captura `*-m5-cuenta-para-reservar.png` |
| 14 | Una franja reservada o bloqueada aparece como Ocupado y no es seleccionable | «criterion 14…»; `in_memory_public_complex_api_test.dart`. Captura `*-m4-horarios.png` |
| 18 | Sin horarios libres: estado vacío con texto claro y acción alternativa; error de carga con «Reintentar» | «a day with every slot taken offers the next day» (`*-m4-dia-sin-horarios-libres.png`); «a complex without courts says so and offers another one» (`*-m3-sin-canchas.png`); «a load error offers Reintentar…» (`*-m3-error.png`) en M3 y en M4 (`court_booking_screen_test.dart`) |

## Estados de la sección Pantallas

| Pantalla | Estado | Prueba o captura |
|---|---|---|
| M3 | Comprobando / no disponible / no encontrado (pantallas existentes) | «a complex that is not available shows the existing state screen…»; «when the detail fails because the complex was suspended meanwhile…» |
| M3 | Cargando (esqueleto de foto, 3 líneas y 2 tarjetas) | `*-m3-cargando.png`; «while loading, a skeleton is announced» |
| M3 | Sin canchas + «Buscar otro complejo» | `*-m3-sin-canchas.png` |
| M3 | Error + «Reintentar» | `*-m3-error.png` |
| M3 | Galería: botones, contador, una sola foto sin controles, foto que falla | «the gallery moves with its buttons…»; «with a single photo there are no controls nor counter» |
| M3 | Descarte del complejo anterior | «opening another complex discards the previous one…» (la respuesta tardía de A nunca se muestra en B) |
| M4 | Nombre del complejo bajo el título; sin sesión | `*-m4-horarios.png` |
| M4 | Todas las franjas ocupadas + «Ver el día siguiente» | `*-m4-dia-sin-horarios-libres.png` |
| M4 | La franja elegida se ocupó al actualizar | «if the slot was taken meanwhile…» |
| M4 | Reintento tras conflicto (con sesión) | «signed in, a conflict shows the notice and the slots are loaded again» |
| M4 | Se vuelve a consultar al volver al primer plano | «coming back to the foreground loads the slots again» |
| M5 | «Iniciar sesión», «Crear cuenta», «Ahora no» | `*-m5-cuenta-para-reservar.png`; pruebas del criterio 13 |
| Todas | Áreas táctiles, etiquetas y contraste | «meets the tap target, label and contrast guidelines» (M3) y la prueba equivalente de M4 |
