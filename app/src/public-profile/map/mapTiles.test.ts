import { describe, expect, it } from 'vitest'
import { resolveTileSource } from './mapTiles'

describe('resolveTileSource', () => {
  it('uses MapTiler with the configured key and its attribution', () => {
    const source = resolveTileSource('key with/space')

    expect(source.urlTemplate).toBe('https://api.maptiler.com/maps/streets-v2/{z}/{x}/{y}.png?key=key%20with%2Fspace')
    expect(source.attribution).toContain('MapTiler')
    expect(source.attribution).toContain('OpenStreetMap')
    expect(source).toMatchObject({ tileSize: 512, zoomOffset: -1 })
  })

  it('falls back to OpenStreetMap, for development only, when no key is configured', () => {
    const source = resolveTileSource(undefined)

    expect(source.urlTemplate).toBe('https://tile.openstreetmap.org/{z}/{x}/{y}.png')
    expect(source.attribution).toContain('OpenStreetMap')
    expect(source).toMatchObject({ tileSize: 256, zoomOffset: 0 })
  })
})
