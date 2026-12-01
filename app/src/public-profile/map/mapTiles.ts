// Tile provider of the map (D10, PLATODO-97): MapTiler Cloud wherever `VITE_MAPTILER_API_KEY` is set (testing and
// production), OpenStreetMap only in development, whose usage policy does not allow production load. The
// attribution of the provider is always visible.

export interface TileSource {
  urlTemplate: string
  attribution: string
  /** MapTiler serves 512 px tiles: Leaflet asks one zoom level less to keep the scale. */
  tileSize: number
  zoomOffset: number
  maxZoom: number
}

const MAPTILER_TILES = 'https://api.maptiler.com/maps/streets-v2/{z}/{x}/{y}.png'
const MAPTILER_ATTRIBUTION =
  '<a href="https://www.maptiler.com/copyright/" target="_blank" rel="noopener">&copy; MapTiler</a> ' +
  '<a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">&copy; OpenStreetMap contributors</a>'

const OSM_TILES = 'https://tile.openstreetmap.org/{z}/{x}/{y}.png'
const OSM_ATTRIBUTION = '&copy; <a href="https://www.openstreetmap.org/copyright" target="_blank" rel="noopener">OpenStreetMap</a>'

const MAX_ZOOM = 19

export function resolveTileSource(mapTilerApiKey: string | undefined): TileSource {
  if (mapTilerApiKey) {
    return {
      urlTemplate: `${MAPTILER_TILES}?key=${encodeURIComponent(mapTilerApiKey)}`,
      attribution: MAPTILER_ATTRIBUTION,
      tileSize: 512,
      zoomOffset: -1,
      maxZoom: MAX_ZOOM,
    }
  }
  return { urlTemplate: OSM_TILES, attribution: OSM_ATTRIBUTION, tileSize: 256, zoomOffset: 0, maxZoom: MAX_ZOOM }
}
