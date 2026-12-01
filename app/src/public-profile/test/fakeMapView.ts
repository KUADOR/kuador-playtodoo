import { waitFor } from '@testing-library/react'
import { vi } from 'vitest'
import type { GeoPoint, NudgeDirection } from '../model/geoPoint'
import type { MapView, MapViewFactory, MapViewOptions } from '../map/mapView'

/** Visible center of the fake map. */
export const FAKE_CENTER: GeoPoint = { latitude: -0.180653, longitude: -78.467838 }
/** Degrees moved by one nudge of the fake map. */
export const FAKE_STEP = 0.0001

const STEPS: Record<NudgeDirection, [number, number]> = {
  north: [FAKE_STEP, 0],
  south: [-FAKE_STEP, 0],
  east: [0, FAKE_STEP],
  west: [0, -FAKE_STEP],
}

/** Map without Leaflet: tests click it with `click(point)` and decide whether its tiles load or fail. */
export function createFakeMap() {
  let options: MapViewOptions | null = null
  const view = {
    showPoint: vi.fn<MapView['showPoint']>(),
    center: () => FAKE_CENTER,
    nudge: ({ latitude, longitude }: GeoPoint, direction: NudgeDirection): GeoPoint => {
      const [dLat, dLon] = STEPS[direction]
      return { latitude: Number((latitude + dLat).toFixed(6)), longitude: Number((longitude + dLon).toFixed(6)) }
    },
    reloadTiles: vi.fn<MapView['reloadTiles']>(),
    destroy: vi.fn<MapView['destroy']>(),
  } satisfies MapView
  const factory: MapViewFactory = (created) => {
    options = created
    return view
  }
  const current = () => {
    if (!options) throw new Error('The map was not created')
    return options
  }
  return {
    factory,
    view,
    options: current,
    /**
     * Resolves once the page created the map. It is created in an effect after the form shows, so a test that
     * talks to the map right after finding the form waits for this first.
     */
    created: () =>
      waitFor(() => {
        if (!options) throw new Error('The map was not created yet')
      }),
    /** Like a click or tap on the map: only an editable map picks the point. */
    click: (point: GeoPoint) => current().editable && current().onPick(point),
    loadTiles: () => current().onTilesLoaded(),
    failTiles: () => current().onTilesFailed(),
  }
}
