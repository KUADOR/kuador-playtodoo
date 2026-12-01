import { CurrentPlatformUser } from '../../core/auth/platform-user';
import { City, Zone } from '../../features/locations/locations-api';
import { MockLocationsBackend } from './mock-locations-backend';
import { MockRequest, MockResponse } from './mock-responses';

const MANAGER: CurrentPlatformUser = {
  id: 'manager',
  displayName: 'Sam Example',
  role: 'OPERATOR',
  capabilities: ['LOCATION_CATALOG_MANAGE'],
};
const WITHOUT_CAPABILITY: CurrentPlatformUser = { ...MANAGER, capabilities: [] };
const QUITO_ID = '0a1b2c3d-4e5f-4a6b-8c7d-9e0f1a2b3c4d';
const INAQUITO_ID = '1c2d3e4f-5a6b-4c7d-8e9f-0a1b2c3d4e5f';

describe('MockLocationsBackend', () => {
  let backend: MockLocationsBackend;

  beforeEach(() => (backend = new MockLocationsBackend()));

  function request(method: string, path: string, body: unknown = null, query = ''): MockRequest {
    return { method, path, query: new URLSearchParams(query), bearerToken: 'token', body };
  }

  const admin = (method: string, path: string, body?: unknown, query?: string): MockResponse =>
    backend.handle(request(method, path, body, query), MANAGER)!;
  const publicRead = (path: string): MockResponse => backend.handlePublic(request('GET', path))!;

  it('requires LOCATION_CATALOG_MANAGE for the administration', () => {
    const response = backend.handle(request('GET', '/locations/cities'), WITHOUT_CAPABILITY);

    expect(response?.status).toBe(403);
    expect((response?.body as { code: string }).code).toBe('CAPABILITY_REVOKED');
  });

  it('ignores the paths of other modules', () => {
    expect(backend.handle(request('GET', '/platform/plans'), MANAGER)).toBeNull();
    expect(backend.handlePublic(request('GET', '/public/complexes/nearby'))).toBeNull();
  });

  it('has no delete operation (D20)', () => {
    expect(backend.handle(request('DELETE', `/locations/cities/${QUITO_ID}`), MANAGER)).toBeNull();
  });

  it('shows a rename at once in the public chained lists (criterion 19)', () => {
    admin('PUT', `/locations/zones/${INAQUITO_ID}`, { name: 'Iñaquito Alto', active: true });

    expect(publicRead(`/public/locations/cities/${QUITO_ID}/zones`).body).toContainEqual({
      id: INAQUITO_ID,
      name: 'Iñaquito Alto',
      type: 'URBAN',
    });
  });

  it('hides a deactivated zone or city from the public lists but keeps it (criterion 20)', () => {
    admin('PUT', `/locations/zones/${INAQUITO_ID}`, { name: 'Iñaquito', active: false });
    const publicZones = publicRead(`/public/locations/cities/${QUITO_ID}/zones`).body as Zone[];
    expect(publicZones.map((zone) => zone.name)).toEqual(['Calderón']);

    admin('PUT', `/locations/cities/${QUITO_ID}`, { name: 'Quito', active: false });
    const publicCities = publicRead('/public/locations/cities').body as City[];
    expect(publicCities.map((city) => city.name)).toEqual(['Guayaquil']);
    expect(publicRead(`/public/locations/cities/${QUITO_ID}/zones`).status).toBe(404);

    const allZones = admin('GET', '/locations/zones', undefined, `cityId=${QUITO_ID}`)
      .body as Zone[];
    expect(allZones.map((zone) => [zone.name, zone.active])).toEqual([
      ['Calderón', true],
      ['Iñaquito', false],
    ]);
  });

  it('adds a city and a zone, which start active and appear in the public lists', () => {
    const city = admin('POST', '/locations/cities', {
      name: 'Loja',
      countryCode: 'EC',
      dpaCode: '1101',
    });
    expect(city.status).toBe(201);
    const cityId = (city.body as City).id;

    const zone = admin('POST', '/locations/zones', {
      cityId,
      name: 'El Sagrario',
      type: 'URBAN',
      dpaCode: null,
    });
    expect(zone.status).toBe(201);
    expect(zone.body).toMatchObject({ cityId, active: true });
    expect(publicRead(`/public/locations/cities/${cityId}/zones`).body).toHaveLength(1);
  });

  it('rejects a repeated name ignoring case and accents, and a repeated DPA code', () => {
    const repeatedName = admin('POST', '/locations/zones', {
      cityId: QUITO_ID,
      name: 'INAQUITO',
      type: 'URBAN',
      dpaCode: null,
    });
    const repeatedCode = admin('POST', '/locations/cities', {
      name: 'Otra',
      countryCode: 'EC',
      dpaCode: '1701',
    });

    expect((repeatedName.body as { code: string }).code).toBe('LOCATION_NAME_TAKEN');
    expect((repeatedCode.body as { code: string }).code).toBe('DPA_CODE_TAKEN');
  });

  it('answers 404 for an unknown city or zone', () => {
    expect(admin('PUT', '/locations/cities/unknown', { name: 'X', active: true }).status).toBe(404);
    expect(admin('PUT', '/locations/zones/unknown', { name: 'X', active: true }).status).toBe(404);
  });
});
