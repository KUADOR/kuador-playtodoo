import { describe, expect, it } from 'vitest'
import { jpegFile } from '../test/photoFiles'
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
} from './photoDraft'
import type { PhotoDraft } from './photoDraft'

const saved = (id: string) => ({ id, url: `https://elsol.example/photos/${id}`, cover: false })
const keys = (draft: PhotoDraft) => draft.items.map(({ key }) => key)

describe('photo draft', () => {
  const base = draftFromPhotos([saved('a'), saved('b'), saved('c')])

  it('starts clean, with the saved photos in order', () => {
    expect(keys(base)).toEqual(['a', 'b', 'c'])
    expect(isPhotoDraftDirty(base)).toBe(false)
  })

  it('moves a photo before or after and ignores moves out of range', () => {
    expect(keys(movePhoto(base, 'b', -1))).toEqual(['b', 'a', 'c'])
    expect(keys(movePhoto(base, 'b', 1))).toEqual(['a', 'c', 'b'])
    expect(movePhoto(base, 'a', -1)).toBe(base)
    expect(movePhoto(base, 'c', 1)).toBe(base)
  })

  it('makes a photo the cover by moving it first', () => {
    const draft = makeCover(base, 'c')

    expect(keys(draft)).toEqual(['c', 'a', 'b'])
    expect(isPhotoDraftDirty(draft)).toBe(true)
  })

  it('remembers removed saved photos so they are deleted when saving', () => {
    const draft = removePhoto(base, 'b')

    expect(keys(draft)).toEqual(['a', 'c'])
    expect(draft.removedIds).toEqual(['b'])
    expect(isPhotoDraftDirty(draft)).toBe(true)
  })

  it('forgets a new photo removed before saving', () => {
    const draft = removePhoto(addPhotos(base, [newPhoto('n1', jpegFile(), 'blob:n1')]), 'n1')

    expect(draft.removedIds).toEqual([])
    expect(isPhotoDraftDirty(draft)).toBe(false)
  })

  it('tracks the upload of a new photo until it becomes a saved one in the same position', () => {
    let draft = addPhotos(draftFromPhotos([saved('a')]), [newPhoto('n1', jpegFile(), 'blob:n1')])
    draft = setUploadStatus(draft, 'n1', 'failed')
    expect(hasFailedUploads(draft)).toBe(true)

    draft = markUploaded(setUploadStatus(draft, 'n1', 'uploading'), 'n1', saved('p1'))

    expect(draft.items[1]).toEqual({ key: 'n1', kind: 'saved', id: 'p1', url: 'https://elsol.example/photos/p1' })
    expect(draft.savedIds).toEqual(['a', 'p1'])
    expect(hasFailedUploads(draft)).toBe(false)
  })

  it('drops a deleted photo from what is saved and from what is pending', () => {
    const draft = markDeleted(removePhoto(base, 'a'), 'a')

    expect(draft.removedIds).toEqual([])
    expect(draft.savedIds).toEqual(['b', 'c'])
    expect(isPhotoDraftDirty(draft)).toBe(false)
  })
})
