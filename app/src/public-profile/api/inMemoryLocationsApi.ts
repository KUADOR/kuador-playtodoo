import { PublicProfileApiError } from './publicProfileApi'
import type { City, LocationsApi, Zone } from './locationsApi'

// Mock of the chained lists of contracts/locations.openapi.yaml. The real catalog (DPA of INEC) is loaded by
// PLATODO-140; the mock only receives sample data.

export interface CityWithZones extends City {
  zones: Zone[]
}

export interface InMemoryLocationsApiOptions {
  cities: CityWithZones[]
  latencyMs?: number
}

const byName = <T extends { name: string }>(items: T[]) => [...items].sort((a, b) => a.name.localeCompare(b.name, 'es'))

export function createInMemoryLocationsApi({ cities, latencyMs = 0 }: InMemoryLocationsApiOptions): LocationsApi {
  const respond = <T>(produce: () => T): Promise<T> =>
    new Promise((resolve, reject) => {
      setTimeout(() => {
        try {
          resolve(structuredClone(produce()))
        } catch (error) {
          reject(error)
        }
      }, latencyMs)
    })

  return {
    listCities: () => respond(() => byName(cities.map(({ id, name }) => ({ id, name })))),
    listZones: (cityId) =>
      respond(() => {
        const city = cities.find(({ id }) => id === cityId)
        if (!city) throw new PublicProfileApiError('CITY_NOT_FOUND', `City ${cityId} not found`)
        return byName(city.zones)
      }),
  }
}
