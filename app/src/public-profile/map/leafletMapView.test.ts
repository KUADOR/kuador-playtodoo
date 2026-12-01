import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { createLeafletMapView } from './leafletMapView'
import { resolveTileSource } from './mapTiles'
import type { MapView, MapViewOptions } from './mapView'

const QUITO = { latitude: -0.1765, longitude: -78.4802 }

let view: MapView | null = null

class ResizeObserverStub {
  observe() {}
  disconnect() {}
}

beforeEach(() => {
  // jsdom has no layout, so it has no ResizeObserver either.
  vi.stubGlobal('ResizeObserver', ResizeObserverStub)
})

function createView(overrides: Partial<MapViewOptions> = {}) {
  const container = document.createElement('div')
  document.body.append(container)
  const options: MapViewOptions = {
    container,
    tiles: resolveTileSource(undefined),
    center: QUITO,
    zoom: 16,
    point: null,
    editable: true,
    labels: { zoomIn: 'Acercar', zoomOut: 'Alejar', marker: 'Ubicación en el mapa' },
    markerClassName: 'marker',
    onPick: vi.fn(),
    onTilesLoaded: vi.fn(),
    onTilesFailed: vi.fn(),
    ...overrides,
  }
  view = createLeafletMapView(options)
  return { container, options, view }
}

afterEach(() => {
  view?.destroy()
  view = null
  document.body.innerHTML = ''
  vi.unstubAllGlobals()
})

describe('createLeafletMapView', () => {
  it('shows the Spanish zoom controls and the attribution of the provider', () => {
    const { container } = createView()

    expect(container.querySelector('[title="Acercar"]')).not.toBeNull()
    expect(container.querySelector('[title="Alejar"]')).not.toBeNull()
    expect(container.querySelector('.leaflet-control-attribution')?.textContent).toContain('OpenStreetMap')
  })

  it('returns the center of the map rounded to 6 decimals', () => {
    const { view } = createView({ center: { latitude: -0.17654321, longitude: -78.48021234 } })

    expect(view.center()).toEqual({ latitude: -0.176543, longitude: -78.480212 })
  })

  it('nudges the point a fixed distance on screen in each direction', () => {
    const { view } = createView()

    const north = view.nudge(QUITO, 'north')
    const east = view.nudge(QUITO, 'east')

    expect(north.latitude).toBeGreaterThan(QUITO.latitude)
    expect(north.longitude).toBe(QUITO.longitude)
    expect(east.longitude).toBeGreaterThan(QUITO.longitude)
    expect(east.latitude).toBe(QUITO.latitude)
  })

  it('shows, moves and hides the marker', () => {
    const { container, view } = createView()

    view.showPoint(QUITO)
    expect(container.querySelectorAll('.marker')).toHaveLength(1)
    view.showPoint({ latitude: -0.18, longitude: -78.48 })
    expect(container.querySelectorAll('.marker')).toHaveLength(1)
    view.showPoint(null)
    expect(container.querySelectorAll('.marker')).toHaveLength(0)
  })
})
