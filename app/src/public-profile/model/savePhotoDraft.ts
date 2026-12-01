import type { Photo, PhotoList, PublicProfileApi } from '../api/publicProfileApi'
import type { NewPhoto, PhotoDraft } from './photoDraft'

// Publishes a photo draft with the per-photo operations of the contract. The api never lets a complex go
// below 1 photo nor above 5, so removals and uploads are interleaved: a removal runs while another photo
// stays on the api; otherwise the next upload runs first. Order and cover are set only when every upload
// succeeded («no se guarda mientras haya una fallida»).

export interface PhotoSaveListener {
  onUploadStarted(key: string): void
  onUploaded(key: string, photo: Photo): void
  onUploadFailed(key: string): void
  onDeleted(photoId: string): void
}

export type PhotoSaveResult = { outcome: 'saved'; list: PhotoList } | { outcome: 'uploads-failed' }

const MIN_PHOTOS_ON_API = 1

/**
 * Rejects with the `PublicProfileApiError` of a removal or of the final ordering; upload failures are
 * reported per photo through `listener` and end with `uploads-failed`.
 */
export async function savePhotoDraft(api: PublicProfileApi, draft: PhotoDraft, listener: PhotoSaveListener): Promise<PhotoSaveResult> {
  const uploads = draft.items.filter((photo): photo is NewPhoto => photo.kind === 'new' && photo.upload !== 'failed')
  const removals = [...draft.removedIds]
  const finalIds = new Map<string, string>()
  draft.items.forEach((photo) => photo.kind === 'saved' && finalIds.set(photo.key, photo.id))
  let photosOnApi = draft.savedIds.length
  let failedUploads = draft.items.filter((photo) => photo.kind === 'new' && photo.upload === 'failed').length

  while (removals.length > 0 || uploads.length > 0) {
    const canRemove = removals.length > 0 && photosOnApi > MIN_PHOTOS_ON_API
    if (canRemove) {
      const photoId = removals.shift() as string
      await api.deletePhoto(photoId)
      listener.onDeleted(photoId)
      photosOnApi -= 1
    } else if (uploads.length > 0) {
      const { key, file } = uploads.shift() as NewPhoto
      listener.onUploadStarted(key)
      try {
        const photo = await api.uploadPhoto(file)
        listener.onUploaded(key, photo)
        finalIds.set(key, photo.id)
        photosOnApi += 1
      } catch {
        // The photo stays in the draft as failed, with «Reintentar» and «Quitar»; the others go on.
        listener.onUploadFailed(key)
        failedUploads += 1
      }
    } else {
      // Only the last photo on the api is left to remove and no upload replaces it: wait for a retry.
      break
    }
  }

  if (failedUploads > 0) return { outcome: 'uploads-failed' }
  const orderedIds = draft.items.map((photo) => finalIds.get(photo.key) as string)
  await api.setCoverPhoto(orderedIds[0])
  return { outcome: 'saved', list: await api.reorderPhotos(orderedIds) }
}
