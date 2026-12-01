# Cambios a documentos compartidos · PLATODO-147

Pantallas W1 y W2 del perfil público en `app` (épica PLATODO-97). Evidencia: `docs/evidence/platodo-147/README.md`.

## docs/architecture.md

En la pieza `app`, agregar el módulo:

- **`src/public-profile/`** · Perfil público del complejo (W1 «Datos y ubicación» y W2 «Fotos»). Puertos
  `PublicProfileApi` (`contracts/public-complexes.openapi.yaml`, etiqueta «Public profile», host del complejo) y
  `LocationsApi` (`contracts/locations.openapi.yaml`, listas encadenadas, host global), cada uno con adaptador HTTP y
  mock en memoria. El mapa es un puerto `MapView` con un adaptador de Leaflet 1.9.4 (D10): la pantalla no depende de
  Leaflet. Las fotos se editan como borrador y se publican al guardar con las operaciones por foto del contrato, sin
  bajar nunca de 1 ni pasar de 5 en la api.

En dependencias de `app`: `leaflet` 1.9.4 (mapa del perfil público; teselas MapTiler fuera de desarrollo y
OpenStreetMap solo en desarrollo).

## app/README.md

En la tabla «Structure», agregar:

```
| `src/public-profile/` | Public profile of the complex (screens W1 and W2): ports, HTTP adapters, in-memory mocks, Leaflet map adapter |
| `src/dev/public-profile/` | Public profile on the api mocks at `/dev/public-profile`, only in development builds |
```

## DESIGN.md

Sin cambios de tokens. Los componentes v4 «Selector de punto en mapa» y «Gestor de fotos» quedan implementados en
`app` (aún por aprobar en la Identidad visual).
