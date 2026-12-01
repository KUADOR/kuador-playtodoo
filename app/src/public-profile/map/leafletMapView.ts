import L from 'leaflet'
import 'leaflet/dist/leaflet.css'
import { roundPoint } from '../model/geoPoint'
import type { GeoPoint, NudgeDirection } from '../model/geoPoint'
import type { MapView, MapViewOptions } from './mapView'

// Adapter of `MapView` over Leaflet 1.9 (D10). On phones one finger scrolls the page: dragging is off and
// the two-finger pinch both zooms and moves the map (Leaflet `touchZoom`); a tap still places the point.

const NUDGE_PIXELS = 20
const MARKER_SIZE_PX = 24
const ATTRIBUTION_PREFIX = '<a href="https://leafletjs.com" target="_blank" rel="noopener">Leaflet</a>'

const NUDGE_OFFSETS: Record<NudgeDirection, [number, number]> = {
  north: [0, -NUDGE_PIXELS],
  south: [0, NUDGE_PIXELS],
  east: [NUDGE_PIXELS, 0],
  west: [-NUDGE_PIXELS, 0],
}

const toLatLng = ({ latitude, longitude }: GeoPoint) => L.latLng(latitude, longitude)
const toPoint = ({ lat, lng }: L.LatLng): GeoPoint => roundPoint({ latitude: lat, longitude: lng })

export function createLeafletMapView(options: MapViewOptions): MapView {
  const { container, tiles, editable, labels, onPick } = options
  const map = L.map(container, {
    center: toLatLng(options.center),
    zoom: options.zoom,
    zoomControl: false,
    dragging: !L.Browser.mobile,
  })
  // Leaflet measures the container once; it may still be unstyled (lazy CSS) or change with the viewport.
  const resizeObserver = new ResizeObserver(() => map.invalidateSize())
  resizeObserver.observe(container)
  map.attributionControl.setPrefix(ATTRIBUTION_PREFIX)
  L.control.zoom({ zoomInTitle: labels.zoomIn, zoomOutTitle: labels.zoomOut }).addTo(map)

  const tileLayer = L.tileLayer(tiles.urlTemplate, {
    attribution: tiles.attribution,
    tileSize: tiles.tileSize,
    zoomOffset: tiles.zoomOffset,
    maxZoom: tiles.maxZoom,
    crossOrigin: true,
  }).addTo(map)
  trackTiles(tileLayer, options)

  // The look goes on an inner element: Leaflet positions the outer one with `transform`, which must stay alone.
  const icon = L.divIcon({
    className: '',
    html: `<span class="${options.markerClassName}"></span>`,
    iconSize: [MARKER_SIZE_PX, MARKER_SIZE_PX],
    iconAnchor: [MARKER_SIZE_PX / 2, MARKER_SIZE_PX],
  })
  let marker: L.Marker | null = null

  function showPoint(point: GeoPoint | null) {
    if (!point) {
      marker?.remove()
      marker = null
      return
    }
    const latLng = toLatLng(point)
    if (!marker) {
      marker = L.marker(latLng, { icon, draggable: editable, keyboard: false, title: labels.marker, alt: labels.marker }).addTo(map)
      marker.on('dragend', () => marker && onPick(toPoint(marker.getLatLng())))
    } else {
      marker.setLatLng(latLng)
    }
    if (!map.getBounds().contains(latLng)) map.panTo(latLng)
  }

  if (editable) map.on('click', (event: L.LeafletMouseEvent) => onPick(toPoint(event.latlng)))
  showPoint(options.point)

  return {
    showPoint,
    center: () => toPoint(map.getCenter()),
    nudge(point, direction) {
      const zoom = map.getZoom()
      const moved = map.project(toLatLng(point), zoom).add(NUDGE_OFFSETS[direction])
      return toPoint(map.unproject(moved, zoom))
    },
    reloadTiles: () => tileLayer.redraw(),
    destroy() {
      resizeObserver.disconnect()
      map.remove()
    },
  }
}

/** The map «loads» with its first tile and «fails» when tiles fail before any of them loaded. */
function trackTiles(tileLayer: L.TileLayer, { onTilesLoaded, onTilesFailed }: MapViewOptions) {
  let anyTileLoaded = false
  tileLayer.on('tileload', () => {
    anyTileLoaded = true
    onTilesLoaded()
  })
  tileLayer.on('tileerror', () => {
    if (!anyTileLoaded) onTilesFailed()
  })
}
