import { useEffect, useId, useRef, useState } from 'react'
import { ArrowDown, ArrowLeft, ArrowRight, ArrowUp, CircleAlert } from 'lucide-react'
import type { LucideIcon } from 'lucide-react'
import { Button } from '../../shared/ui'
import a11y from '../../shared/ui/a11y.module.css'
import { formatPoint } from '../model/geoPoint'
import type { GeoPoint, NudgeDirection } from '../model/geoPoint'
import { PROFILE_TEXT } from '../model/profileText'
import type { TileSource } from './mapTiles'
import type { MapView, MapViewFactory } from './mapView'
import styles from './MapPointPicker.module.css'

const TEXT = PROFILE_TEXT.map

/** Mainland Ecuador, where the MVP starts, when the complex has no point yet. */
const DEFAULT_CENTER: GeoPoint = { latitude: -1.5, longitude: -78.5 }
const DEFAULT_ZOOM = 7
const POINT_ZOOM = 16

const NUDGES: { direction: NudgeDirection; Icon: LucideIcon }[] = [
  { direction: 'north', Icon: ArrowUp },
  { direction: 'south', Icon: ArrowDown },
  { direction: 'west', Icon: ArrowLeft },
  { direction: 'east', Icon: ArrowRight },
]

type TilesState = 'loading' | 'loaded' | 'failed'

export interface MapPointPickerProps {
  point: GeoPoint | null
  onChange(point: GeoPoint): void
  editable: boolean
  tiles: TileSource
  createMapView: MapViewFactory
  /** Validation message; it marks the picker as invalid. */
  error?: string
}

/**
 * Selector de punto en mapa (DESIGN.md v4). The point is placed with a click or tap, adjusted by dragging
 * the marker, or set without a pointer: «Colocar en el centro del mapa» and the «Mover marcador» arrows.
 */
export function MapPointPicker({ point, onChange, editable, tiles, createMapView, error }: MapPointPickerProps) {
  const containerRef = useRef<HTMLDivElement>(null)
  const viewRef = useRef<MapView | null>(null)
  const latest = useRef({ point, onChange })
  useEffect(() => {
    latest.current = { point, onChange }
  })
  const [tilesState, setTilesState] = useState<TilesState>('loading')
  const [announcement, setAnnouncement] = useState('')
  const labelId = useId()
  const errorId = useId()

  function pick(next: GeoPoint) {
    latest.current.onChange(next)
    setAnnouncement(TEXT.pointChanged(formatPoint(next)))
  }

  useEffect(() => {
    const container = containerRef.current
    if (!container) return
    const initialPoint = latest.current.point
    const view = createMapView({
      container,
      tiles,
      center: initialPoint ?? DEFAULT_CENTER,
      zoom: initialPoint ? POINT_ZOOM : DEFAULT_ZOOM,
      point: initialPoint,
      editable,
      labels: { zoomIn: TEXT.zoomIn, zoomOut: TEXT.zoomOut, marker: TEXT.label },
      markerClassName: styles.marker,
      onPick: pick,
      onTilesLoaded: () => setTilesState('loaded'),
      onTilesFailed: () => setTilesState('failed'),
    })
    viewRef.current = view
    return () => {
      view.destroy()
      viewRef.current = null
    }
    // The map is created once per provider and mode; the point is synced by the effect below.
  }, [createMapView, tiles, editable])

  useEffect(() => {
    viewRef.current?.showPoint(point)
  }, [point])

  function retryTiles() {
    setTilesState('loading')
    viewRef.current?.reloadTiles()
  }

  function placeAtCenter() {
    const view = viewRef.current
    if (view) pick(view.center())
  }

  function nudge(direction: NudgeDirection) {
    const view = viewRef.current
    if (view && point) pick(view.nudge(point, direction))
  }

  return (
    <div className={styles.picker} role="group" aria-labelledby={labelId} aria-describedby={error ? errorId : undefined}>
      <p id={labelId} className={styles.label}>
        {TEXT.label}
      </p>
      {editable && <p className={styles.help}>{TEXT.help}</p>}
      <div className={styles.frame} data-invalid={error ? true : undefined}>
        <div ref={containerRef} className={styles.map} role="region" aria-label={TEXT.region} />
        {tilesState === 'loading' && (
          <div className={styles.overlay} aria-hidden="true">
            <span className={styles.skeleton} />
          </div>
        )}
        {tilesState === 'failed' && (
          <div className={styles.overlay}>
            <div className={styles.failure} role="alert">
              <p>{TEXT.error}</p>
              <Button variant="secondary" label={PROFILE_TEXT.retry} onClick={retryTiles} />
            </div>
          </div>
        )}
      </div>
      <p className={styles.point}>{point ? TEXT.point(formatPoint(point)) : TEXT.noPoint}</p>
      {editable && (
        <div className={styles.controls}>
          <Button
            variant="secondary"
            label={TEXT.placeAtCenter}
            onClick={placeAtCenter}
            aria-describedby={error ? errorId : undefined}
            data-error-focus={error ? true : undefined}
          />
          <div className={styles.nudges} role="group" aria-label={TEXT.nudgeGroup}>
            {NUDGES.map(({ direction, Icon }) => (
              <button
                key={direction}
                type="button"
                className={`${styles.nudge} ${a11y.focusRing}`}
                aria-label={TEXT.nudge[direction]}
                disabled={!point}
                onClick={() => nudge(direction)}
              >
                <Icon className={styles.icon} aria-hidden="true" />
              </button>
            ))}
          </div>
        </div>
      )}
      {error && (
        <p id={errorId} className={styles.error}>
          <CircleAlert className={styles.icon} aria-hidden="true" />
          <span>{error}</span>
        </p>
      )}
      <p className={a11y.visuallyHidden} aria-live="polite">
        {announcement}
      </p>
    </div>
  )
}
