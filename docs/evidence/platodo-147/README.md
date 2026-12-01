# Evidencia · PLATODO-147 · app: perfil público (datos, ubicación y fotos)

Pantallas W1 «Datos y ubicación» y W2 «Fotos» de la épica PLATODO-97 en `app`, contra los mocks de
`contracts/public-complexes.openapi.yaml` y `contracts/locations.openapi.yaml`. Fecha: 2026-11-30.

## Cómo verificar

```bash
cd app
pnpm install --frozen-lockfile
pnpm lint && pnpm typecheck && pnpm test && pnpm build
pnpm dev --port <puerto>   # abrir /dev/public-profile (solo en desarrollo)
```

- `/dev/public-profile` y `/dev/public-profile/photos`: cada pestaña con su dirección.
- `?solo-lectura`: un rol que puede leer pero no editar (D16).
- `?falla-subida`: todas las subidas fallan, para ver el estado de foto fallida.
- Sin `VITE_MAPTILER_API_KEY` el mapa usa OpenStreetMap (solo desarrollo); con la clave, MapTiler.

## Resultado

| Comprobación | Resultado |
|---|---|
| `pnpm lint` (oxlint, sin avisos) | En verde |
| `pnpm typecheck` | En verde |
| `pnpm test` | 27 archivos, 272 pruebas en verde (71 del módulo y de rutas) |
| `pnpm build` | En verde; Leaflet queda fuera del bundle de producción (solo lo usa la pantalla de desarrollo) |
| Navegador (Chromium, Playwright 1.65.1), 1280 × 900 y 390 × 844 | Recorrido completo sin errores de página; capturas abajo |

**Prueba inestable corregida (devolución de QA):** `bookings/screens/StaffCalendarPage.test.tsx` fallaba a veces en
CI (run 46489291775) y en `develop`. Tras guardar, el día se recarga sin quitar las filas viejas, y la prueba leía la
fila una sola vez. Ahora espera el texto nuevo con `waitFor` (solo cambia la prueba). El arreglo va en el PR #53
hacia `develop` y también en esta rama. Con el arreglo: 6 de 6 corridas completas en verde en `develop` y 4 de 4 en
esta rama.

## Criterios de la épica

| Criterio (Diseño de la solución v5) | Pruebas | Capturas |
|---|---|---|
| 8 · El propietario marca el punto, elige ciudad y zona y guarda; solo se envían latitud y longitud, sin geocodificación inversa | `PublicProfilePage.test.tsx`: «saves name, address, city, zone and only latitude and longitude…», «places the point with a click, without a pointer…», «chains the zone to the city…»; `profileForm.test.ts` | `*-3-datos-guardados.png` |
| 9 · Un complejo incompleto no aparece y `app` indica qué falta | `PublicProfilePage.test.tsx`: «shows the skeleton, then what is missing…», «refreshes what is missing after the photos are saved» | `*-1-datos-vacio.png`, `*-3-datos-guardados.png` («Falta: fotos») |
| 10 · Guardar con 0 o más de 5 fotos se impide, con mensaje en español de mínimo 1 y máximo 5 | `ProfilePhotosTab.test.tsx`: «does not save with 0 photos…», «adds none of the chosen files when they do not fit…», «disables «Agregar fotos» at 5 photos…»; `savePhotoDraft.test.ts` (la api nunca baja de 1 ni pasa de 5) | `*-5-fotos-minimo.png` |
| 11 · Un archivo que no es JPG, PNG o WEBP por su firma, o de más de 5 MB, se rechaza | `photoFile.test.ts` (firma y límite exacto de 5 MB); `ProfilePhotosTab.test.tsx`: «rejects … before uploading it», «shows the Spanish text of the contract when the api rejects a file…» | `*-6-fotos-archivo-no-valido.png` |

## Capturas (`docs/screenshots/platodo-147/`, prefijos `escritorio-` y `movil-`)

1. `1-datos-vacio`: perfil sin datos, aviso de lo que falta y mapa sin marcador.
2. `2-datos-validacion`: errores de validación; el foco va al primer error.
3. `3-datos-guardados`: ciudad y zona elegidas, punto marcado y guardado.
4. `4-fotos-vacio`, 5. `5-fotos-minimo`, 6. `6-fotos-archivo-no-valido`.
7. `7-fotos-sin-guardar`: 3 fotos nuevas, la tercera elegida como portada, nada publicado.
8. `8-fotos-guardadas`, 9. `9-descartar-cambios` (diálogo al cambiar de pestaña con cambios).
10. `10-fotos-subida-fallida`: «No se pudo subir.» con «Reintentar» y «Quitar».
11. `11-datos-solo-lectura`.

## Pendiente

- **Navegación y sesión de la web del complejo** (condición 9 del diseño): `app` aún no tiene navegación lateral ni
  sesión del personal. Las pantallas se sirven solo en desarrollo (`/dev/public-profile`) y `canEdit` lo recibe la
  página. Conectarlas a la ruta real y al rol de la sesión queda para PLATODO-149.
- **Integración con la api real** (PLATODO-149): los adaptadores HTTP están hechos y probados. Las listas de
  ubicaciones viven en el host global (`api.<dominio>`), distinto del host del complejo: la integración define su URL
  base y la api debe permitir CORS desde los subdominios para `GET /public/locations/**`.
- **MapTiler**: la URL de teselas `streets-v2` (512 px, `zoomOffset -1`) y la atribución salen de la documentación
  pública de MapTiler, que no se pudo consultar desde esta sesión: validarlas con la clave real
  `[POR VALIDAR en pruebas]`.
- Progreso de subida: indeterminado por foto (`fetch` no informa el avance de la subida).
- Componentes v4 de la Identidad visual (selector de punto en mapa y gestor de fotos): siguen por aprobar.
