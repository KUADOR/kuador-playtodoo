/** Point marked by the complex on the map: latitude and longitude only (no reverse geocoding, D12). */
export interface GeoPoint {
  latitude: number
  longitude: number
}

/** The contract stores decimal degrees with 6 decimals (about 11 cm). */
const COORDINATE_DECIMALS = 6

export function roundPoint({ latitude, longitude }: GeoPoint): GeoPoint {
  const round = (value: number) => Number(value.toFixed(COORDINATE_DECIMALS))
  return { latitude: round(latitude), longitude: round(longitude) }
}

/** «-0.176500, -78.480200»: the text under the map and the screen reader announcement. */
export function formatPoint({ latitude, longitude }: GeoPoint): string {
  return `${latitude.toFixed(COORDINATE_DECIMALS)}, ${longitude.toFixed(COORDINATE_DECIMALS)}`
}

export function samePoint(a: GeoPoint | null, b: GeoPoint | null): boolean {
  if (a === null || b === null) return a === b
  return a.latitude === b.latitude && a.longitude === b.longitude
}

export type NudgeDirection = 'north' | 'south' | 'east' | 'west'
