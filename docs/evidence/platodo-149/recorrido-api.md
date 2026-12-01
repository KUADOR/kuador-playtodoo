# Recorrido de extremo a extremo · búsqueda de canchas cercanas (corrida 1796136235)

Entorno local por subdominios (`*.localhost:41000`), api real, sin mock. 2026-12-01T14:43:55Z.
Punto del jugador: -0.250000, -76.700000. Complejos de la corrida: `busq1796136235*`.

| # | CA | Paso | Solicitud | Esperado | Obtenido | Resultado |
|---|---|---|---|---|---|---|
| 1 | — | Plan publicado para dar de alta los complejos | `POST api/platform/plans/{id}/publication` | 200 PUBLISHED | 200 PUBLISHED | OK |
| 2 | 11 | Catálogo real del INEC cargado: ciudades activas y Quito | `GET api/public/locations/cities` | 200 223 1 | 200 223 1 | OK |
| 3 | 11 | Zonas de Quito con parroquias urbanas y rurales | `GET api/public/locations/cities/{Quito}/zones` | 200 Iñaquito RURAL+URBAN | 200 Iñaquito RURAL+URBAN | OK |
| 4 | 19 | Un OPERATOR sin la función no cambia el catálogo | `POST api/locations/zones` | 403 | 403 | OK |
| 5 | 19 | El SUPER_ADMIN da la función «catálogo de ubicaciones» | `PUT api/platform/operator-capabilities` | 200 | 200 | OK |
| 6 | 19 | Con la función, el OPERATOR agrega una zona | `POST api/locations/zones` | 201 Zona E2E 1796136235 true | 201 Zona E2E 1796136235 true | OK |
| 7 | 19 | La lista de app la muestra de inmediato | `GET api/public/locations/cities/{Quito}/zones` | 1 | 1 | OK |
| 8 | 19 | Un renombre se ve de inmediato | `PUT api/locations/zones/{id} → GET .../zones` | Zona E2E renombrada 1796136235 | Zona E2E renombrada 1796136235 | OK |
| 9 | 20 | No hay borrado: la zona sigue en el catálogo | `DELETE api/locations/zones/{id}` | no 2xx · 1 | no 2xx · 1 | OK |
| 10 | — | Alta de 6 complejos; cada propietario inicia sesión en su subdominio | `POST api/platform/complexes ×6` | 6 | 6 | OK |
| 11 | 9 | Un perfil nuevo dice qué le falta | `GET a/public-profile` | 200 false ADDRESS,LOCATION_POINT,PHOTO,ZONE | 200 false ADDRESS,LOCATION_POINT,PHOTO,ZONE | OK |
| 12 | 8 | El propietario guarda punto, ciudad y zona | `PUT a/public-profile` | 200 Iñaquito Quito | 200 Iñaquito Quito | OK |
| 13 | 8 | El catálogo guarda latitud, longitud, ciudad y zona | `SQL global.complex_catalog` | -0.241007|-76.700000|81d01144-c1b3-453a-a364-17d9b937f039|3f4eceaa-bd96-457e-9f9f-82078bfd34e0 | -0.241007|-76.700000|81d01144-c1b3-453a-a364-17d9b937f039|3f4eceaa-bd96-457e-9f9f-82078bfd34e0 | OK |
| 14 | 9 | Sin foto el complejo no es visible | `SQL complex_catalog.visible de D` | false | false | OK |
| 15 | 9 | app indica qué falta | `GET d/public-profile` | 200 PHOTO | 200 PHOTO | OK |
| 16 | 10 | Quinta foto aceptada | `POST a/public-profile/photos` | 201 | 201 | OK |
| 17 | 10 | La sexta foto se rechaza | `POST a/public-profile/photos` | 422 PHOTO_LIMIT_REACHED | 422 PHOTO_LIMIT_REACHED | OK |
| 18 | 10 | La única foto no se quita | `DELETE b/public-profile/photos/{id}` | 422 PHOTO_MINIMUM_REQUIRED | 422 PHOTO_MINIMUM_REQUIRED | OK |
| 19 | 11 | Un archivo que no es imagen por su firma se rechaza | `POST c/public-profile/photos` | 422 PHOTO_TYPE_NOT_ALLOWED | 422 PHOTO_TYPE_NOT_ALLOWED | OK |
| 20 | 11 | Una foto de más de 5 MB se rechaza | `POST c/public-profile/photos` | 413 PHOTO_TOO_LARGE | 413 PHOTO_TOO_LARGE | OK |
| 21 | 11 | Lo rechazado no se guarda | `GET c/public-profile/photos` | 1 | 1 | OK |
| 22 | 1, 2 | Cercanos por distancia; menos de 10 a 10 km amplía a 15 km | `GET api/public/complexes/nearby` | 200 15 true busq1796136235a busq1796136235c busq1796136235b busq1796136235e | 200 15 true busq1796136235a busq1796136235c busq1796136235b busq1796136235e | OK |
| 23 | 2 | Ningún resultado pasa de 15 km | `GET api/public/complexes/nearby` | true | true | OK |
| 24 | 6 | Tarjeta: nombre, dirección, foto de portada y distancia | `GET api/public/complexes/nearby` | Complejo A 1796136235|Dirección de prueba Complejo A 1796136235|Iñaquito|1|portada | Complejo A 1796136235|Dirección de prueba Complejo A 1796136235|Iñaquito|1|portada | OK |
| 25 | 6, 7 | Sin canchas registradas no hay precio (épica de alta de canchas pendiente) | `GET api/public/complexes/nearby` | null null USD | null null USD | OK |
| 26 | 6 | La foto de portada se sirve en el host del complejo | `GET a/public/complex/photos/{id}` | 200 image/png | 200 image/png | OK |
| 27 | 4 | Sugerencias de zonas del catálogo de Ecuador | `GET api/public/locations/zones/suggestions?text=iñaqu` | 200 Iñaquito, Quito | 200 Iñaquito, Quito | OK |
| 28 | 5 | Sin coincidencias: lista vacía, sin búsqueda de texto libre | `GET api/public/locations/zones/suggestions?text=zzzzqq` | 200 0 | 200 0 | OK |
| 29 | 4, 6 | Complejos de la zona, sin distancia | `GET api/public/complexes/by-zone?zoneId={Iñaquito}` | 200 busq1796136235a busq1796136235b busq1796136235c busq1796136235f false | 200 busq1796136235a busq1796136235b busq1796136235c busq1796136235f false | OK |
| 30 | 16 | El nombre nuevo se ve en la búsqueda | `PUT b/public-profile → GET api/public/complexes/nearby` | Complejo B renombrado 1796136235 | Complejo B renombrado 1796136235 | OK |
| 31 | 19, 20 | Desactivar la zona que usa E | `PUT api/locations/zones/{id} active=false` | 200 false | 200 false | OK |
| 32 | 19 | La lista de app deja de ofrecerla de inmediato | `GET api/public/locations/cities/{Quito}/zones` | 0 | 0 | OK |
| 33 | 20 | E conserva su zona | `SQL complex_catalog.zone_id de E` | 17e2db42-b911-4ae0-80cc-eeacf370288d | 17e2db42-b911-4ae0-80cc-eeacf370288d | OK |
| 34 | 20 | E sigue en la búsqueda por cercanía | `GET api/public/complexes/nearby` | 1 | 1 | OK |
| 35 | 20 | La zona inactiva ya no se busca | `GET api/public/complexes/by-zone?zoneId={inactiva}` | 404 ZONE_NOT_FOUND | 404 ZONE_NOT_FOUND | OK |
| 36 | 3 | Suspender C | `POST api/platform/complexes/{C}/status-changes` | 200 SUSPENDED | 200 SUSPENDED | OK |
| 37 | 3 | C no aparece en cercanos | `GET api/public/complexes/nearby` | busq1796136235a busq1796136235b busq1796136235e | busq1796136235a busq1796136235b busq1796136235e | OK |
| 38 | 3 | C no aparece en su zona | `GET api/public/complexes/by-zone?zoneId={Iñaquito}` | busq1796136235a busq1796136235b busq1796136235f | busq1796136235a busq1796136235b busq1796136235f | OK |
| 39 | 12 | Detalle sin sesión, leído del complejo | `GET a/public/complex` | 200 Complejo A 1796136235 Iñaquito 5 | 200 Complejo A 1796136235 Iñaquito 5 | OK |
| 40 | 12, 18 | Sin canchas registradas, el detalle no lista canchas (épica de alta de canchas pendiente) | `GET a/public/complex` | 0 | 0 | OK |
| 41 | 12 | Disponibilidad de una cancha que no existe | `GET a/public/courts/{id}/availability` | 404 COURT_NOT_FOUND | 404 COURT_NOT_FOUND | OK |
| 42 | 3 | El detalle de un complejo suspendido responde como el control de estado | `GET c/public/complex` | 403 TENANT_UNAVAILABLE | 403 TENANT_UNAVAILABLE | OK |
| 43 | 17 | Una foto de A pedida en el host de B no existe | `GET b/public/complex/photos/{foto de A}` | 404 PHOTO_NOT_FOUND | 404 PHOTO_NOT_FOUND | OK |
| 44 | 17 | La sesión del propietario de A no abre el perfil de B | `GET b/public-profile (token de A)` | 401 UNAUTHENTICATED | 401 UNAUTHENTICATED | OK |
| 45 | 8 | app, en el subdominio del complejo, lee las listas del host global | `GET api/public/locations/cities (Origin del complejo)` | * | * | OK |
| 46 | — | La administración del catálogo sigue cerrada a otros orígenes | `GET api/locations/cities (Origin del complejo)` | sin CORS | sin CORS | OK |

**Los 46 pasos pasaron.**
