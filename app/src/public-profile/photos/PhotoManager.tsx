import { useId, useRef } from 'react'
import type { ChangeEvent, DragEvent } from 'react'
import { ArrowLeft, ArrowRight, CircleAlert, ImagePlus, RotateCcw, Star, Trash2 } from 'lucide-react'
import type { LucideIcon } from 'lucide-react'
import a11y from '../../shared/ui/a11y.module.css'
import type { DraftPhoto } from '../model/photoDraft'
import { PROFILE_TEXT } from '../model/profileText'
import styles from './PhotoManager.module.css'

const TEXT = PROFILE_TEXT.photos
const ACCEPTED_TYPES = 'image/jpeg,image/png,image/webp'

/** Actions of a photo, also used to put the focus back on the same control after it moves. */
export type PhotoAction = 'move-before' | 'move-after' | 'make-cover' | 'remove' | 'retry'

export interface PhotoManagerProps {
  items: DraftPhoto[]
  maxPhotos: number
  editable: boolean
  /** Saving: every control is disabled. */
  busy: boolean
  onAdd(files: File[]): void
  onMove(key: string, offset: number): void
  onMakeCover(key: string): void
  onRemove(key: string): void
  onRetry(key: string): void
}

/** Gestor de fotos (DESIGN.md v4): everything is done with buttons, without dragging. */
export function PhotoManager({ items, maxPhotos, editable, busy, onAdd, onMove, onMakeCover, onRemove, onRetry }: PhotoManagerProps) {
  return (
    <ol className={styles.grid} aria-label={TEXT.listLabel}>
      {items.map((photo, index) => (
        <PhotoTile
          key={photo.key}
          photo={photo}
          position={index + 1}
          isLast={index === items.length - 1}
          editable={editable}
          busy={busy}
          onMove={onMove}
          onMakeCover={onMakeCover}
          onRemove={onRemove}
          onRetry={onRetry}
        />
      ))}
      {editable && (
        <li className={styles.tile}>
          <AddPhotos full={items.length >= maxPhotos} maxPhotos={maxPhotos} disabled={busy} onAdd={onAdd} />
        </li>
      )}
    </ol>
  )
}

interface PhotoTileProps extends Pick<PhotoManagerProps, 'editable' | 'busy' | 'onMove' | 'onMakeCover' | 'onRemove' | 'onRetry'> {
  photo: DraftPhoto
  position: number
  isLast: boolean
}

function PhotoTile({ photo, position, isLast, editable, busy, onMove, onMakeCover, onRemove, onRetry }: PhotoTileProps) {
  const failed = photo.kind === 'new' && photo.upload === 'failed'
  const uploading = photo.kind === 'new' && photo.upload === 'uploading'
  const isCover = position === 1
  return (
    <li className={styles.tile} data-photo-key={photo.key} data-failed={failed || undefined}>
      <div className={styles.frame}>
        <img className={styles.image} src={photo.kind === 'saved' ? photo.url : photo.previewUrl} alt={TEXT.alt(position)} />
        {isCover && (
          <span className={styles.coverBadge}>
            <Star className={styles.icon} aria-hidden="true" />
            {TEXT.cover}
          </span>
        )}
      </div>
      {uploading && <progress className={styles.progress} aria-label={TEXT.uploading(position)} />}
      {failed && (
        <p className={styles.failure}>
          <CircleAlert className={styles.icon} aria-hidden="true" />
          {TEXT.uploadFailed}
        </p>
      )}
      {editable && (
        <div className={styles.actions}>
          {failed && <IconAction action="retry" Icon={RotateCcw} label={TEXT.retry(position)} disabled={busy} onClick={() => onRetry(photo.key)} />}
          <IconAction action="move-before" Icon={ArrowLeft} label={TEXT.moveBefore(position)} disabled={busy || isCover} onClick={() => onMove(photo.key, -1)} />
          <IconAction action="move-after" Icon={ArrowRight} label={TEXT.moveAfter(position)} disabled={busy || isLast} onClick={() => onMove(photo.key, 1)} />
          <IconAction action="remove" Icon={Trash2} label={TEXT.remove(position)} disabled={busy} onClick={() => onRemove(photo.key)} />
          {!isCover && (
            <button
              type="button"
              className={`${styles.textAction} ${a11y.focusRing}`}
              data-action="make-cover"
              aria-label={`${TEXT.makeCover}${TEXT.photoSuffix(position)}`}
              disabled={busy}
              onClick={() => onMakeCover(photo.key)}
            >
              {TEXT.makeCover}
            </button>
          )}
        </div>
      )}
    </li>
  )
}

interface IconActionProps {
  action: PhotoAction
  Icon: LucideIcon
  label: string
  disabled: boolean
  onClick(): void
}

function IconAction({ action, Icon, label, disabled, onClick }: IconActionProps) {
  return (
    <button
      type="button"
      className={`${styles.iconAction} ${a11y.focusRing}`}
      data-action={action}
      aria-label={label}
      title={label}
      disabled={disabled}
      onClick={onClick}
    >
      <Icon className={styles.icon} aria-hidden="true" />
    </button>
  )
}

interface AddPhotosProps {
  full: boolean
  maxPhotos: number
  disabled: boolean
  onAdd(files: File[]): void
}

/** «Agregar fotos» opens the file picker (camera or gallery on phones); dropping files is a shortcut. */
function AddPhotos({ full, maxPhotos, disabled, onAdd }: AddPhotosProps) {
  const inputRef = useRef<HTMLInputElement>(null)
  const hintId = useId()

  function pick(event: ChangeEvent<HTMLInputElement>) {
    const files = [...(event.target.files ?? [])]
    event.target.value = ''
    if (files.length > 0) onAdd(files)
  }

  function drop(event: DragEvent<HTMLButtonElement>) {
    event.preventDefault()
    if (full || disabled) return
    const files = [...event.dataTransfer.files]
    if (files.length > 0) onAdd(files)
  }

  return (
    <>
      <button
        type="button"
        className={`${styles.add} ${a11y.focusRing}`}
        data-action="add"
        disabled={full || disabled}
        aria-describedby={full ? hintId : undefined}
        onClick={() => inputRef.current?.click()}
        onDragOver={(event) => event.preventDefault()}
        onDrop={drop}
      >
        <ImagePlus className={styles.addIcon} aria-hidden="true" />
        {TEXT.add}
      </button>
      {full && (
        <p id={hintId} className={styles.hint}>
          {TEXT.maxReached(maxPhotos)}
        </p>
      )}
      <input ref={inputRef} className={a11y.visuallyHidden} type="file" accept={ACCEPTED_TYPES} multiple tabIndex={-1} aria-hidden="true" onChange={pick} />
    </>
  )
}
