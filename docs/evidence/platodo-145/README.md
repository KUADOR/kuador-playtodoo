# Evidencia · PLATODO-145 · movil: Cerca de ti y búsqueda por ciudad o zona

Pantallas M1 y M2 de «Pantallas · PLATODO-97» contra el mock del contrato (`contracts/public-complexes.openapi.yaml` y `contracts/locations.openapi.yaml`), con los componentes v4 de la Identidad visual: tarjeta de complejo y buscador con autocompletado.

## Cómo verificar

```bash
cd movil
flutter pub get
flutter analyze      # sin problemas
flutter test         # 221 pruebas en verde
```

Para probarlo en un emulador (solo en debug): `flutter run` → «Buscar canchas con datos de prueba». El permiso es el del dispositivo; la posición es el punto de ejemplo del contrato (Quito), así los complejos de prueba siempre están cerca.

Las capturas salen de una compilación web temporal de esa misma vista previa (fuera del repo), con Playwright en 390 × 844 (móvil) y 1280 × 800 (escritorio). Las fotos de los complejos de prueba no existen: se ve el marcador de imagen, que es el estado «foto que no carga».

## Criterios (Diseño de la solución v5) y dónde se prueban

| # | Criterio | Prueba |
|---|---|---|
| 1 | Con ubicación, complejos por distancia ascendente, solo del catálogo global | `nearby_screen_test.dart` «with permission, lists nearby complexes by distance»; `in_memory_public_catalog_test.dart` «lists complexes by ascending distance within 10 km». M1 solo usa `ComplexSearchApi` (host global); no llama a ningún host de complejo |
| 2 | Menos de 10 a 10 km: se amplía a 15 km y se avisa; nunca más de 15 km | «tells when the radius widened to 15 km»; «widens to 15 km with fewer than 10, never further» |
| 3 | Un complejo suspendido no aparece | Lo filtra la `api` (solo lista visibles); la app muestra lo que devuelve. Se verifica en la integración (PLATODO-149) |
| 4 | Sin permiso: sugerencias de zonas del catálogo y, al elegir una, sus complejos | «a denied permission opens the search by city or zone»; `zone_search_screen_test.dart` «focuses the field and offers zones of the catalog», «picking a zone lists its complexes without distance» |
| 5 | Sin coincidencias: «No hay sugerencias» y no se busca texto libre | «without matches says so and searches nothing» |
| 6 | Tarjeta: nombre, dirección, rango de precios por hora en USD, primera foto y distancia solo en «Cerca de ti»; un solo precio sin rango | `complex_search_text_test.dart`; `app_complex_card_test.dart`; «a single price is shown without range»; «picking a zone lists its complexes without distance» |

## Estados de la sección Pantallas

| Pantalla | Estado | Prueba o captura |
|---|---|---|
| M1 | Sin permiso pedido (explicación) | `movil-m1-sin-permiso.png`, `escritorio-m1-sin-permiso.png`; «explains the use before asking for the permission» |
| M1 | Cargando (3 tarjetas esqueleto, «Buscando complejos cercanos») | `*-m1-cargando.png`; «shows skeletons while it searches» |
| M1 | Lista con aviso de radio ampliado | `*-m1-cercanos.png` |
| M1 | Cargando más / error al cargar más | «loads the next page when scrolled to the end»; «a failed next page keeps the list and can be retried» |
| M1 | Vacío | «empty: offers the search by city or zone» |
| M1 | Error de carga + Reintentar | «error: retries the search» |
| M1 | Ubicación apagada | «location turned off: offers to turn it on» |
| M1 | No se obtiene la ubicación | «position not found: retries» |
| M1 | Permiso bloqueado | «a blocked permission points to the settings» |
| M1 | Foto que no carga | todas las capturas; «a photo that fails shows a placeholder and keeps the data» |
| M2 | Sugerencias | `*-m2-sugerencias.png` |
| M2 | Sin sugerencias | `*-m2-sin-sugerencias.png` |
| M2 | Fallan las sugerencias (no bloquea) | «failed suggestions do not block the field» |
| M2 | Resultados «Complejos en {zona}» sin distancia | `*-m2-resultados.png` |
| M2 | Vacío + «Cambiar zona» (enfoca y selecciona el texto) | «empty zone offers to change the zone» |
| M2 | Error + Reintentar (conserva el texto) | «a failed zone search keeps the text and retries» |
| M2 | Zona ya no activa (`ZONE_NOT_FOUND`) | «a zone no longer active asks for another one» |
| M2 | Teclado: flechas, Enter y Escape; respuestas atrasadas ignoradas | «arrows move the active suggestion and Escape closes»; «a late suggestion answer is ignored» |
| M2 | «Usar mi ubicación» vuelve a M1; bloqueado → «Abrir ajustes» | ««Usar mi ubicación» in M2 comes back to nearby results»; «with the permission blocked, points to the settings» |
