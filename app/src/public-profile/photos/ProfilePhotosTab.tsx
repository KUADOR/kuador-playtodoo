import { useCallback, useEffect, useLayoutEffect, useReducer, useRef, useState } from 'react'
import { Alert, Button } from '../../shared/ui'
import a11y from '../../shared/ui/a11y.module.css'
import { PublicProfileApiError } from '../api/publicProfileApi'
import type { Photo, PhotoList, PublicProfileApi } from '../api/publicProfileApi'
import {
  addPhotos,
  draftFromPhotos,
  hasFailedUploads,
  isPhotoDraftDirty,
  makeCover,
  markDeleted,
  markUploaded,
  movePhoto,
  newPhoto,
  removePhoto,
  setUploadStatus,
} from '../model/photoDraft'
import type { NewPhoto, PhotoDraft, UploadStatus } from '../model/photoDraft'
import { checkPhotoFile } from '../model/photoFile'
import { PROFILE_TEXT, problemText } from '../model/profileText'
import { savePhotoDraft } from '../model/savePhotoDraft'
import { useRemoteData } from '../screens/useRemoteData'
import styles from '../screens/PublicProfile.module.css'
import { PhotoManager } from './PhotoManager'
import { browserPreviewUrls } from './previewUrls'
import type { PreviewUrls } from './previewUrls'
import type { PhotoAction } from './PhotoManager'

const TEXT = PROFILE_TEXT.photos

export interface ProfilePhotosTabProps {
  api: PublicProfileApi
  canEdit: boolean
  previewUrls?: PreviewUrls
  /** The photos were saved: what is missing to appear in the search may have changed. */
  onSaved(): void
  onDirtyChange(dirty: boolean): void
}

/** Pantalla W2 · Fotos: from 1 to 5 photos; the first one is the cover. */
export function ProfilePhotosTab({ api, canEdit, previewUrls = browserPreviewUrls, onSaved, onDirtyChange }: ProfilePhotosTabProps) {
  const loadPhotos = useCallback(() => api.listPhotos(), [api])
  const photos = useRemoteData(loadPhotos)

  if (photos.data.status === 'loading') {
    return (
      <div className={styles.photoSkeleton} aria-busy="true">
        <span className={a11y.visuallyHidden}>{TEXT.loading}</span>
        <span className={styles.skeletonBlock} />
        <span className={styles.skeletonBlock} />
      </div>
    )
  }
  if (photos.data.status === 'error') {
    return <Alert variant="error" title={TEXT.loadError} actions={<Button variant="secondary" label={PROFILE_TEXT.retry} onClick={photos.retry} />} />
  }
  return <PhotoEditor list={photos.data.data} api={api} canEdit={canEdit} previewUrls={previewUrls} onSaved={onSaved} onDirtyChange={onDirtyChange} />
}

type DraftAction =
  | { type: 'reset'; photos: Photo[] }
  | { type: 'add'; photos: NewPhoto[] }
  | { type: 'remove'; key: string }
  | { type: 'move'; key: string; offset: number }
  | { type: 'make-cover'; key: string }
  | { type: 'upload-status'; key: string; status: UploadStatus }
  | { type: 'uploaded'; key: string; photo: Photo }
  | { type: 'deleted'; photoId: string }

function draftReducer(draft: PhotoDraft, action: DraftAction): PhotoDraft {
  switch (action.type) {
    case 'reset':
      return draftFromPhotos(action.photos)
    case 'add':
      return addPhotos(draft, action.photos)
    case 'remove':
      return removePhoto(draft, action.key)
    case 'move':
      return movePhoto(draft, action.key, action.offset)
    case 'make-cover':
      return makeCover(draft, action.key)
    case 'upload-status':
      return setUploadStatus(draft, action.key, action.status)
    case 'uploaded':
      return markUploaded(draft, action.key, action.photo)
    case 'deleted':
      return markDeleted(draft, action.photoId)
  }
}

type Feedback =
  | { kind: 'none' }
  | { kind: 'saved' }
  | { kind: 'error'; message: string }
  | { kind: 'notice'; message: string }

interface FocusTarget {
  key: string | null
  action: PhotoAction | 'add'
}

interface PhotoEditorProps extends Required<Omit<ProfilePhotosTabProps, 'api'>> {
  list: PhotoList
  api: PublicProfileApi
}

function PhotoEditor({ list, api, canEdit, previewUrls, onSaved, onDirtyChange }: PhotoEditorProps) {
  const { minPhotos, maxPhotos } = list
  const [draft, dispatch] = useReducer(draftReducer, list.photos, draftFromPhotos)
  const [saving, setSaving] = useState(false)
  const [feedback, setFeedback] = useState<Feedback>({ kind: 'none' })
  const [announcement, setAnnouncement] = useState('')
  const [focusTarget, setFocusTarget] = useState<FocusTarget | null>(null)
  const containerRef = useRef<HTMLDivElement>(null)
  const draftRef = useRef(draft)
  useEffect(() => {
    draftRef.current = draft
  }, [draft])
  const dirty = isPhotoDraftDirty(draft)

  useEffect(() => onDirtyChange(dirty), [dirty, onDirtyChange])
  useEffect(() => () => revokePreviews(draftRef.current, previewUrls), [previewUrls])
  useLayoutEffect(() => {
    if (focusTarget) focusControl(containerRef.current, focusTarget)
  }, [focusTarget])

  async function add(files: File[]) {
    const room = maxPhotos - draft.items.length
    if (files.length > room) {
      setFeedback({ kind: 'notice', message: TEXT.tooMany(minPhotos, maxPhotos, room) })
      return
    }
    const checks = await Promise.all(files.map((file) => checkPhotoFile(file)))
    const accepted = files.filter((_, index) => checks[index].valid)
    dispatch({ type: 'add', photos: accepted.map((file) => newPhoto(crypto.randomUUID(), file, previewUrls.create(file))) })
    const rejected = accepted.length < files.length
    setFeedback(rejected ? { kind: 'notice', message: TEXT.invalidFile } : { kind: 'none' })
    if (accepted.length > 0) setAnnouncement(TEXT.added(accepted.length))
  }

  function move(key: string, offset: number) {
    const position = draft.items.findIndex((photo) => photo.key === key) + offset + 1
    dispatch({ type: 'move', key, offset })
    setAnnouncement(TEXT.moved(position, draft.items.length))
    setFocusTarget({ key, action: offset < 0 ? 'move-before' : 'move-after' })
    setFeedback({ kind: 'none' })
  }

  function cover(key: string) {
    dispatch({ type: 'make-cover', key })
    setAnnouncement(TEXT.madeCover)
    setFocusTarget({ key, action: 'move-after' })
    setFeedback({ kind: 'none' })
  }

  function remove(key: string) {
    const index = draft.items.findIndex((photo) => photo.key === key)
    const item = draft.items[index]
    if (item?.kind === 'new') previewUrls.revoke(item.previewUrl)
    const neighbor = draft.items[index + 1] ?? draft.items[index - 1]
    dispatch({ type: 'remove', key })
    setAnnouncement(TEXT.removed(draft.items.length - 1))
    setFocusTarget(neighbor ? { key: neighbor.key, action: 'remove' } : { key: null, action: 'add' })
    setFeedback({ kind: 'none' })
  }

  function retry(key: string) {
    dispatch({ type: 'upload-status', key, status: 'pending' })
    void save(setUploadStatus(draft, key, 'pending'))
  }

  async function save(current: PhotoDraft = draft) {
    if (hasFailedUploads(current)) {
      setFeedback({ kind: 'error', message: TEXT.failedPending })
      return
    }
    if (current.items.length < minPhotos) {
      setFeedback({ kind: 'error', message: TEXT.belowMinimum(minPhotos, maxPhotos) })
      return
    }
    setSaving(true)
    setFeedback({ kind: 'none' })
    try {
      const result = await savePhotoDraft(api, current, {
        onUploadStarted: (key) => dispatch({ type: 'upload-status', key, status: 'uploading' }),
        onUploaded: (key, photo) => {
          revokePreviews({ ...current, items: current.items.filter((item) => item.key === key) }, previewUrls)
          dispatch({ type: 'uploaded', key, photo })
        },
        onUploadFailed: (key) => dispatch({ type: 'upload-status', key, status: 'failed' }),
        onDeleted: (photoId) => dispatch({ type: 'deleted', photoId }),
      })
      if (result.outcome === 'saved') {
        revokePreviews(draftRef.current, previewUrls)
        dispatch({ type: 'reset', photos: result.list.photos })
        setFeedback({ kind: 'saved' })
        onSaved()
      } else {
        setFeedback({ kind: 'error', message: TEXT.failedPending })
      }
    } catch (error) {
      const code = error instanceof PublicProfileApiError ? error.code : undefined
      setFeedback({ kind: 'error', message: problemText(code, TEXT.saveError) })
    } finally {
      setSaving(false)
    }
  }

  const count = draft.items.length
  return (
    <div ref={containerRef} className={styles.form} aria-busy={saving || undefined}>
      {!canEdit && <Alert variant="info" title={PROFILE_TEXT.readOnly}>{TEXT.readOnly}</Alert>}
      <div>
        <p className={styles.lead}>{TEXT.rules(minPhotos, maxPhotos)}</p>
        <p className={styles.counter}>{TEXT.count(count, maxPhotos)}</p>
        {canEdit && <p className={styles.muted}>{TEXT.formats}</p>}
      </div>
      {count === 0 && <p className={styles.empty}>{TEXT.empty}</p>}
      <PhotoManager
        items={draft.items}
        maxPhotos={maxPhotos}
        editable={canEdit}
        busy={saving}
        onAdd={(files) => void add(files)}
        onMove={move}
        onMakeCover={cover}
        onRemove={remove}
        onRetry={retry}
      />
      {feedback.kind === 'notice' && <Alert variant="warning" title={feedback.message} />}
      {feedback.kind === 'error' && <Alert variant="error" title={feedback.message} />}
      {feedback.kind === 'saved' && <Alert variant="success" title={TEXT.saved} />}
      {canEdit && dirty && feedback.kind === 'none' && <p className={styles.muted}>{TEXT.unsaved}</p>}
      {canEdit && (
        <div className={styles.actions}>
          <Button label={TEXT.save} loading={saving} loadingLabel={TEXT.saving} className={styles.submit} onClick={() => void save()} />
        </div>
      )}
      <p className={a11y.visuallyHidden} aria-live="polite">
        {announcement}
      </p>
    </div>
  )
}

function revokePreviews(draft: PhotoDraft, previewUrls: PreviewUrls) {
  draft.items.forEach((photo) => photo.kind === 'new' && previewUrls.revoke(photo.previewUrl))
}

/** Puts the focus on the same control of the photo or, when it is disabled now, on its nearest enabled one. */
function focusControl(container: HTMLElement | null, { key, action }: FocusTarget) {
  if (!container) return
  const scope = key ? [...container.querySelectorAll<HTMLElement>('[data-photo-key]')].find((tile) => tile.dataset.photoKey === key) : container
  const preferred = scope?.querySelector<HTMLButtonElement>(`[data-action="${action}"]:not(:disabled)`)
  const fallback = scope?.querySelector<HTMLButtonElement>('button:not(:disabled)')
  ;(preferred ?? fallback)?.focus()
}
