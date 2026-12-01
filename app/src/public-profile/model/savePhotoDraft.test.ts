import { describe, expect, it, vi } from 'vitest'
import { createInMemoryPublicProfileApi } from '../api/inMemoryPublicProfileApi'
import type { Photo, PublicProfileApi } from '../api/publicProfileApi'
import { jpegFile } from '../test/photoFiles'
import { addPhotos, draftFromPhotos, makeCover, newPhoto, removePhoto } from './photoDraft'
import type { PhotoDraft } from './photoDraft'
import { savePhotoDraft } from './savePhotoDraft'
import type { PhotoSaveListener } from './savePhotoDraft'

function apiWith(photoIds: string[], failUploadOf: (file: File) => boolean = () => false) {
  let next = 0
  const photos: Photo[] = photoIds.map((id, index) => ({ id, url: `/photos/${id}`, cover: index === 0 }))
  return createInMemoryPublicProfileApi({ cities: [], photos, newId: () => `up${++next}`, failUploadOf })
}

const listener = (): PhotoSaveListener => ({
  onUploadStarted: vi.fn(),
  onUploaded: vi.fn(),
  onUploadFailed: vi.fn(),
  onDeleted: vi.fn(),
})

const savedDraft = async (api: PublicProfileApi): Promise<PhotoDraft> => draftFromPhotos((await api.listPhotos()).photos)
const newPhotos = (...keys: string[]) => keys.map((key) => newPhoto(key, jpegFile(`${key}.jpg`), `blob:${key}`))
const ids = async (api: PublicProfileApi) => (await api.listPhotos()).photos.map(({ id }) => id)

describe('savePhotoDraft', () => {
  it('publishes the new order with the chosen cover first', async () => {
    const api = apiWith(['a', 'b', 'c'])
    const draft = makeCover(await savedDraft(api), 'c')

    const result = await savePhotoDraft(api, draft, listener())

    expect(result.outcome).toBe('saved')
    expect(await ids(api)).toEqual(['c', 'a', 'b'])
  })

  it('replaces every photo with 5 new ones without going below 1 nor above 5 on the api', async () => {
    const api = apiWith(['a', 'b'])
    let draft = await savedDraft(api)
    draft = removePhoto(removePhoto(draft, 'a'), 'b')
    draft = addPhotos(draft, newPhotos('n1', 'n2', 'n3', 'n4', 'n5'))
    const events = listener()

    const result = await savePhotoDraft(api, draft, events)

    expect(result.outcome).toBe('saved')
    expect(await ids(api)).toEqual(['up1', 'up2', 'up3', 'up4', 'up5'])
    expect(events.onDeleted).toHaveBeenCalledWith('a')
    expect(events.onDeleted).toHaveBeenCalledWith('b')
  })

  it('keeps the draft order when new photos are mixed with saved ones', async () => {
    const api = apiWith(['a'])
    let draft = addPhotos(await savedDraft(api), newPhotos('n1'))
    draft = makeCover(draft, 'n1')

    await savePhotoDraft(api, draft, listener())

    expect(await ids(api)).toEqual(['up1', 'a'])
  })

  it('reports a failed upload, keeps the other photos and does not publish the order', async () => {
    const api = apiWith(['a'], (file) => file.name === 'n1.jpg')
    const reorder = vi.spyOn(api, 'reorderPhotos')
    const draft = makeCover(addPhotos(await savedDraft(api), newPhotos('n1', 'n2')), 'n2')
    const events = listener()

    const result = await savePhotoDraft(api, draft, events)

    expect(result).toEqual({ outcome: 'uploads-failed' })
    expect(events.onUploadFailed).toHaveBeenCalledWith('n1')
    expect(events.onUploaded).toHaveBeenCalledWith('n2', expect.objectContaining({ id: 'up1' }))
    expect(reorder).not.toHaveBeenCalled()
    expect(await ids(api)).toEqual(['a', 'up1'])
  })

  it('never removes the last photo on the api when its replacement failed to upload', async () => {
    const api = apiWith(['a'], () => true)
    const draft = addPhotos(removePhoto(await savedDraft(api), 'a'), newPhotos('n1'))

    const result = await savePhotoDraft(api, draft, listener())

    expect(result.outcome).toBe('uploads-failed')
    expect(await ids(api)).toEqual(['a'])
  })
})
