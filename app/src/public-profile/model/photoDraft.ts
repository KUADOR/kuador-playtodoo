import type { Photo } from '../api/publicProfileApi'

// Unsaved edition of the photos of the complex (Pantallas W2): nothing is published until «Guardar fotos», and
// discarding the changes brings back what is saved. Pure functions: the screen keeps the draft in a reducer.

export type UploadStatus = 'pending' | 'uploading' | 'failed'

export type DraftPhoto =
  | { key: string; kind: 'saved'; id: string; url: string }
  | { key: string; kind: 'new'; file: File; previewUrl: string; upload: UploadStatus }

export interface PhotoDraft {
  /** In display order: the first one is the cover. */
  items: DraftPhoto[]
  /** Saved photos the owner removed; they are deleted on the api when saving. */
  removedIds: string[]
  /** Ids of the saved photos, in their saved order. */
  savedIds: string[]
}

export type NewPhoto = Extract<DraftPhoto, { kind: 'new' }>

export function draftFromPhotos(photos: Photo[]): PhotoDraft {
  return {
    items: photos.map(({ id, url }) => ({ key: id, kind: 'saved', id, url })),
    removedIds: [],
    savedIds: photos.map(({ id }) => id),
  }
}

export function newPhoto(key: string, file: File, previewUrl: string): NewPhoto {
  return { key, kind: 'new', file, previewUrl, upload: 'pending' }
}

export function addPhotos(draft: PhotoDraft, photos: NewPhoto[]): PhotoDraft {
  return { ...draft, items: [...draft.items, ...photos] }
}

export function removePhoto(draft: PhotoDraft, key: string): PhotoDraft {
  const item = draft.items.find((photo) => photo.key === key)
  if (!item) return draft
  return {
    ...draft,
    items: draft.items.filter((photo) => photo.key !== key),
    removedIds: item.kind === 'saved' ? [...draft.removedIds, item.id] : draft.removedIds,
  }
}

/** Moves the photo `offset` positions (−1 before, +1 after). Out of range moves are ignored. */
export function movePhoto(draft: PhotoDraft, key: string, offset: number): PhotoDraft {
  const from = draft.items.findIndex((photo) => photo.key === key)
  const to = from + offset
  if (from === -1 || to < 0 || to >= draft.items.length) return draft
  const items = [...draft.items]
  const [moved] = items.splice(from, 1)
  items.splice(to, 0, moved)
  return { ...draft, items }
}

/** The cover is always the first photo. */
export function makeCover(draft: PhotoDraft, key: string): PhotoDraft {
  return movePhoto(draft, key, -draft.items.findIndex((photo) => photo.key === key))
}

export function setUploadStatus(draft: PhotoDraft, key: string, upload: UploadStatus): PhotoDraft {
  return mapItem(draft, key, (photo) => (photo.kind === 'new' ? { ...photo, upload } : photo))
}

/** The upload succeeded: the item becomes a saved photo in the same position. */
export function markUploaded(draft: PhotoDraft, key: string, photo: Photo): PhotoDraft {
  return {
    ...mapItem(draft, key, () => ({ key, kind: 'saved', id: photo.id, url: photo.url })),
    savedIds: [...draft.savedIds, photo.id],
  }
}

export function markDeleted(draft: PhotoDraft, photoId: string): PhotoDraft {
  return {
    ...draft,
    removedIds: draft.removedIds.filter((id) => id !== photoId),
    savedIds: draft.savedIds.filter((id) => id !== photoId),
  }
}

export function hasFailedUploads(draft: PhotoDraft): boolean {
  return draft.items.some((photo) => photo.kind === 'new' && photo.upload === 'failed')
}

export function isPhotoDraftDirty(draft: PhotoDraft): boolean {
  if (draft.removedIds.length > 0) return true
  if (draft.items.some((photo) => photo.kind === 'new')) return true
  return draft.items.some((photo, index) => photo.kind === 'saved' && photo.id !== draft.savedIds[index])
}

function mapItem(draft: PhotoDraft, key: string, change: (photo: DraftPhoto) => DraftPhoto): PhotoDraft {
  return { ...draft, items: draft.items.map((photo) => (photo.key === key ? change(photo) : photo)) }
}
