import { createHttpClient } from './httpClient'
import type { City, LocationsApi, Zone } from './locationsApi'

const CITIES_PATH = '/public/locations/cities'

/**
 * Adapter of the chained lists over `fetch`. They live on the global host of the api (not on the host of
 * the complex) and need no session, so no credentials are sent.
 */
export function createHttpLocationsApi(globalApiBaseUrl: string, fetchFn: typeof fetch = fetch): LocationsApi {
  const send = createHttpClient(globalApiBaseUrl, fetchFn, 'omit')
  return {
    listCities: () => send<City[]>(CITIES_PATH),
    listZones: (cityId) => send<Zone[]>(`${CITIES_PATH}/${encodeURIComponent(cityId)}/zones`),
  }
}
