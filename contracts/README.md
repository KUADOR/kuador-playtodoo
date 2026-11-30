# API contracts

OpenAPI 3.1 contracts of the `api`. Clients (`movil`, `app`, `backoffice`) and the backend build against these files.

| Contract | Module | Decision |
|---|---|---|
| `bookings.openapi.yaml` | Bookings | ADR-006 (`docs/adr/ADR-006-prevencion-de-reservas-duplicadas.md`) |
| `tenancy.openapi.yaml` | Tenancy, Identity and access, Audit | ADR-002, ADR-003, ADR-009 to ADR-013 (`docs/adr/`) |
| `platform-backoffice.openapi.yaml` | Plans and subscriptions, Identity and access, Support access, Audit, Tenancy (global host, `backoffice`) | ADR-014 to ADR-020; adjusts ADR-011 and ADR-013 (`docs/adr/`) |
| `public-complexes.openapi.yaml` | Public catalog (search, global host), Complexes and courts (public detail, availability and public profile, tenant host) | ADR-008 (`docs/adr/ADR-008-catalogo-global-de-complejos.md`) |
| `locations.openapi.yaml` | Locations: cities and zones of Ecuador, public lists and administration by Kuador (global host) | ADR-008 (D12, D19 to D24) |

The platform tenant and access-session operations of `tenancy.openapi.yaml` are `deprecated`: `platform-backoffice.openapi.yaml` replaces them (see `x-replaced-by` on each operation).

Tenant-host operations (`{subdomain}.playtodoo.com/api/v1`) of every contract also answer `404 TENANT_NOT_FOUND` and `403 TENANT_UNAVAILABLE`, as described in `tenancy.openapi.yaml`.

## Lint

```bash
cd contracts
npx --yes @redocly/cli@2.83.0 lint *.openapi.yaml
```

Rules live in `redocly.yaml`. CI runs the same command (`.github/workflows/contracts.yml`).

## Mock

```bash
cd contracts
npx --yes @stoplight/prism-cli@5 mock -p 4010 bookings.openapi.yaml
```

Send any bearer token (`Authorization: Bearer dev`). Pick a specific response with the `Prefer` header, for example:

```bash
curl -X POST http://127.0.0.1:4010/bookings/0b8f3c1e-2d4a-4b6c-8e0f-1a2b3c4d5e6f/confirm \
  -H 'Authorization: Bearer dev' -H 'Prefer: code=409, example=expired'
```

Tenancy mock (tenant and global operations on the same port, because Prism ignores the host):

```bash
cd contracts
npx --yes @stoplight/prism-cli@5 mock -p 4011 tenancy.openapi.yaml

# Screens of the complex web and movil
curl http://127.0.0.1:4011/tenant                                  # 200 ACTIVE
curl http://127.0.0.1:4011/tenant -H 'Prefer: code=403'            # TENANT_UNAVAILABLE
curl http://127.0.0.1:4011/tenant -H 'Prefer: code=404'            # TENANT_NOT_FOUND

# Subdomain rules
curl http://127.0.0.1:4011/subdomains/admin/availability -H 'Prefer: example=reserved'
```

Platform backoffice mock (complexes, plans, subscriptions, capabilities and support sessions):

```bash
cd contracts
npx --yes @stoplight/prism-cli@5 mock -p 4012 platform-backoffice.openapi.yaml

curl http://127.0.0.1:4012/me -H 'Authorization: Bearer dev' -H 'Prefer: example=operator'
curl http://127.0.0.1:4012/complexes/5f1c2a3b-4d5e-4f6a-8b7c-9d0e1f2a3b4c \
  -H 'Authorization: Bearer dev' -H 'Prefer: example=suspended'
curl -X POST http://127.0.0.1:4012/complexes/5f1c2a3b-4d5e-4f6a-8b7c-9d0e1f2a3b4c/status-changes \
  -H 'Authorization: Bearer dev' -H 'Content-Type: application/json' \
  -H 'Prefer: code=422, example=transitionNotAllowed' -d '{"targetStatus":"ACTIVE","version":3}'
```

Public complexes mock (search, public detail, availability and public profile; global and tenant
operations on the same port):

```bash
cd contracts
npx --yes @stoplight/prism-cli@5 mock -p 4013 public-complexes.openapi.yaml

curl 'http://127.0.0.1:4013/public/complexes/nearby?lat=-0.18&lon=-78.46'
curl 'http://127.0.0.1:4013/public/complexes/nearby?lat=-0.18&lon=-78.46' -H 'Prefer: example=expanded'
curl 'http://127.0.0.1:4013/public/complexes/nearby?lat=-0.18&lon=-78.46' -H 'Prefer: example=empty'
curl 'http://127.0.0.1:4013/public/courts/6d5c4b3a-2f1e-4d0c-9b8a-7f6e5d4c3b2a/availability?date=2026-12-04'
curl http://127.0.0.1:4013/public-profile -H 'Authorization: Bearer dev' -H 'Prefer: example=incomplete'
curl -X DELETE http://127.0.0.1:4013/public-profile/photos/3f2b8c1d-5e6f-4a7b-8c9d-0e1f2a3b4c5d \
  -H 'Authorization: Bearer dev' -H 'Prefer: code=422'
```

Locations mock (zone suggestions, chained lists and the backoffice catalog):

```bash
cd contracts
npx --yes @stoplight/prism-cli@5 mock -p 4014 locations.openapi.yaml

curl 'http://127.0.0.1:4014/public/locations/zones/suggestions?text=inaq'
curl 'http://127.0.0.1:4014/public/locations/zones/suggestions?text=xx' -H 'Prefer: example=none'
curl http://127.0.0.1:4014/public/locations/cities/0a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c4d/zones
curl -X PUT http://127.0.0.1:4014/locations/zones/1c2d3e4f-5a6b-4c7d-8e9f-0a1b2c3d4e5f \
  -H 'Authorization: Bearer dev' -H 'Content-Type: application/json' \
  -H 'Prefer: code=409, example=nameTaken' -d '{"name":"Iñaquito","active":true}'
```

Support views on the complex host use the staff operations of `bookings.openapi.yaml` with
`X-Support-Session`; `Prefer: example=suspendedSupport` on `GET /staff/bookings` returns entries
with `inactive: true`.

Note: Prism answers invalid request bodies with `422`; the real `api` answers them with `400 INVALID_REQUEST`.
