// Port of the chained lists of contracts/locations.openapi.yaml (`Public locations`, global host, no session).

export interface City {
  id: string
  name: string
}

export type ZoneType = 'URBAN' | 'RURAL'

export interface Zone {
  id: string
  name: string
  type: ZoneType
}

export interface LocationsApi {
  /** Active cities (cantons), ordered by name. */
  listCities(): Promise<City[]>
  /** Active zones (urban and rural parishes) of an active city, ordered by name. */
  listZones(cityId: string): Promise<Zone[]>
}
