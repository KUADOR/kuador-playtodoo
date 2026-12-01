import { CurrentPlatformUser } from '../../core/auth/platform-user';
import {
  City,
  CreateCityRequest,
  CreateZoneRequest,
  LOCATION_COUNTRY_CODE,
  UpdateLocationRequest,
  Zone,
  ZoneType,
} from '../../features/locations/locations-api';
import { normalizeName } from '../../features/locations/name-filter';
import { MockRequest, MockResponse, created, ok, problem } from './mock-responses';

/*
 * In-memory stand-in of contracts/locations.openapi.yaml, seeded only with the contract examples
 * (it is not the INEC catalog). Development builds only. The public chained lists read the same
 * data, so a change made in «Ubicaciones» shows up there at once, as in the api (criterion 19).
 */

const NAME_MAX_LENGTH = 80;
const CITY_DPA_CODE = /^[0-9]{4}$/;
const ZONE_DPA_CODE = /^[0-9]{6}$/;
const ZONE_TYPES: readonly ZoneType[] = ['URBAN', 'RURAL'];

const ADMIN_PREFIX = '/locations/';
const PUBLIC_CITIES_PATH = '/public/locations/cities';
const PUBLIC_ZONES_OF_CITY = /^\/public\/locations\/cities\/([^/]+)\/zones$/;
const ITEM_PATH = /^\/locations\/(cities|zones)\/([^/]+)$/;

const QUITO_ID = '0a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c4d';

const byName = (a: { name: string }, b: { name: string }) => a.name.localeCompare(b.name, 'es');

export class MockLocationsBackend {
  private readonly cities: City[] = [
    {
      id: '2b3c4d5e-6f7a-4b8c-9d0e-1f2a3b4c5d6e',
      name: 'Guayaquil',
      countryCode: LOCATION_COUNTRY_CODE,
      dpaCode: null,
      active: true,
    },
    {
      id: QUITO_ID,
      name: 'Quito',
      countryCode: LOCATION_COUNTRY_CODE,
      dpaCode: '1701',
      active: true,
    },
  ];
  private readonly zones: Zone[] = [
    {
      id: '7e8f9a0b-1c2d-4e3f-8a4b-5c6d7e8f9a0b',
      cityId: QUITO_ID,
      name: 'Calderón',
      type: 'RURAL',
      dpaCode: null,
      active: true,
    },
    {
      id: '1c2d3e4f-5a6b-4c7d-8e9f-0a1b2c3d4e5f',
      cityId: QUITO_ID,
      name: 'Iñaquito',
      type: 'URBAN',
      dpaCode: null,
      active: true,
    },
  ];
  private nextId = 1;

  /** The public chained lists (no session), or null if `request` is not one of them. */
  handlePublic(request: MockRequest): MockResponse | null {
    if (request.method !== 'GET') {
      return null;
    }
    if (request.path === PUBLIC_CITIES_PATH) {
      return ok(this.cities.filter((city) => city.active).map(({ id, name }) => ({ id, name })));
    }
    const zonesOfCity = PUBLIC_ZONES_OF_CITY.exec(request.path);
    if (zonesOfCity === null) {
      return null;
    }
    const city = this.cities.find((candidate) => candidate.id === zonesOfCity[1]);
    if (!city?.active) {
      return problem(404, 'CITY_NOT_FOUND');
    }
    return ok(
      this.zonesOf(city.id)
        .filter((zone) => zone.active)
        .map(({ id, name, type }) => ({ id, name, type })),
    );
  }

  /** The «Location catalog» operations, or null if `request` is not one of them. */
  handle(request: MockRequest, user: CurrentPlatformUser): MockResponse | null {
    if (!request.path.startsWith(ADMIN_PREFIX)) {
      return null;
    }
    if (!user.capabilities.includes('LOCATION_CATALOG_MANAGE')) {
      return problem(403, 'CAPABILITY_REVOKED');
    }
    const route = `${request.method} ${request.path}`;
    switch (route) {
      case 'GET /locations/cities':
        return ok([...this.cities].sort(byName));
      case 'POST /locations/cities':
        return this.createCity(request.body as CreateCityRequest);
      case 'GET /locations/zones':
        return this.listZones(request.query.get('cityId') ?? '');
      case 'POST /locations/zones':
        return this.createZone(request.body as CreateZoneRequest);
    }
    const item = ITEM_PATH.exec(request.path);
    if (request.method !== 'PUT' || item === null) {
      return null;
    }
    const body = request.body as UpdateLocationRequest;
    return item[1] === 'cities' ? this.updateCity(item[2], body) : this.updateZone(item[2], body);
  }

  private listZones(cityId: string): MockResponse {
    return this.cities.some((city) => city.id === cityId)
      ? ok(this.zonesOf(cityId))
      : problem(404, 'CITY_NOT_FOUND');
  }

  private createCity(body: CreateCityRequest): MockResponse {
    const dpaCode = body.dpaCode ?? null;
    if (!isValidName(body.name) || (dpaCode !== null && !CITY_DPA_CODE.test(dpaCode))) {
      return problem(400, 'INVALID_REQUEST');
    }
    const conflict =
      this.nameTaken(this.cities, body.name) ?? this.dpaCodeTaken(this.cities, dpaCode);
    if (conflict !== null) {
      return conflict;
    }
    const city: City = {
      id: this.newId(),
      name: body.name.trim(),
      countryCode: LOCATION_COUNTRY_CODE,
      dpaCode,
      active: true,
    };
    this.cities.push(city);
    return created(city);
  }

  private createZone(body: CreateZoneRequest): MockResponse {
    const dpaCode = body.dpaCode ?? null;
    const validType = ZONE_TYPES.includes(body.type);
    if (
      !isValidName(body.name) ||
      !validType ||
      (dpaCode !== null && !ZONE_DPA_CODE.test(dpaCode))
    ) {
      return problem(400, 'INVALID_REQUEST');
    }
    if (!this.cities.some((city) => city.id === body.cityId)) {
      return problem(404, 'CITY_NOT_FOUND');
    }
    const conflict =
      this.nameTaken(this.zonesOf(body.cityId), body.name) ??
      this.dpaCodeTaken(this.zones, dpaCode);
    if (conflict !== null) {
      return conflict;
    }
    const zone: Zone = {
      id: this.newId(),
      cityId: body.cityId,
      name: body.name.trim(),
      type: body.type,
      dpaCode,
      active: true,
    };
    this.zones.push(zone);
    return created(zone);
  }

  private updateCity(id: string, body: UpdateLocationRequest): MockResponse {
    const index = this.cities.findIndex((city) => city.id === id);
    if (index < 0) {
      return problem(404, 'CITY_NOT_FOUND');
    }
    return this.update(this.cities, index, body);
  }

  private updateZone(id: string, body: UpdateLocationRequest): MockResponse {
    const index = this.zones.findIndex((zone) => zone.id === id);
    if (index < 0) {
      return problem(404, 'ZONE_NOT_FOUND');
    }
    const siblings = this.zonesOf(this.zones[index].cityId);
    return this.update(this.zones, index, body, siblings);
  }

  /** Rename and (de)activate in place; the name stays unique among `siblings`. */
  private update<T extends City | Zone>(
    items: T[],
    index: number,
    body: UpdateLocationRequest,
    siblings: readonly (City | Zone)[] = items,
  ): MockResponse {
    if (!isValidName(body.name) || typeof body.active !== 'boolean') {
      return problem(400, 'INVALID_REQUEST');
    }
    const current = items[index];
    const others = siblings.filter((item) => item.id !== current.id);
    const conflict = this.nameTaken(others, body.name);
    if (conflict !== null) {
      return conflict;
    }
    const updated = { ...current, name: body.name.trim(), active: body.active };
    items[index] = updated;
    return ok(updated);
  }

  private zonesOf(cityId: string): Zone[] {
    return this.zones.filter((zone) => zone.cityId === cityId).sort(byName);
  }

  private nameTaken(items: readonly { name: string }[], name: string): MockResponse | null {
    const wanted = normalizeName(name);
    return items.some((item) => normalizeName(item.name) === wanted)
      ? problem(409, 'LOCATION_NAME_TAKEN')
      : null;
  }

  private dpaCodeTaken(
    items: readonly { dpaCode: string | null }[],
    dpaCode: string | null,
  ): MockResponse | null {
    return dpaCode !== null && items.some((item) => item.dpaCode === dpaCode)
      ? problem(409, 'DPA_CODE_TAKEN')
      : null;
  }

  private newId(): string {
    return `mock-location-${this.nextId++}`;
  }
}

function isValidName(name: unknown): name is string {
  return (
    typeof name === 'string' && name.trim().length > 0 && name.trim().length <= NAME_MAX_LENGTH
  );
}
