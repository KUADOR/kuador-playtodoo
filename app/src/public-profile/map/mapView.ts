import type { GeoPoint, NudgeDirection } from '../model/geoPoint'
import type { TileSource } from './mapTiles'

// Port of the interactive map used by the point picker. The screen depends on it; `leafletMapView` adapts
// Leaflet to it, and tests use a fake.

export interface MapViewOptions {
  container: HTMLElement
  tiles: TileSource
  center: GeoPoint
  zoom: number
  point: GeoPoint | null
  /** Click, tap and marker drag place the point only when editable. */
  editable: boolean
  labels: { zoomIn: string; zoomOut: string; marker: string }
  /** CSS class of the marker, so its look comes from the design tokens. */
  markerClassName: string
  onPick(point: GeoPoint): void
  onTilesLoaded(): void
  onTilesFailed(): void
}

export interface MapView {
  /** Shows, moves or hides the marker, and brings it into view. */
  showPoint(point: GeoPoint | null): void
  /** Center of the visible map, rounded like a stored point. */
  center(): GeoPoint
  /** `point` moved a fixed distance on screen, so the step follows the zoom. */
  nudge(point: GeoPoint, direction: NudgeDirection): GeoPoint
  reloadTiles(): void
  destroy(): void
}

export type MapViewFactory = (options: MapViewOptions) => MapView
