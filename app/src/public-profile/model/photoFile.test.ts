import { describe, expect, it } from 'vitest'
import { disguisedGifFile, jpegFile, pngFile, webpFile } from '../test/photoFiles'
import { checkPhotoFile, MAX_PHOTO_BYTES } from './photoFile'

describe('checkPhotoFile', () => {
  it.each([
    ['JPG', jpegFile()],
    ['PNG', pngFile()],
    ['WEBP', webpFile()],
  ])('accepts a %s by its signature', async (format, file) => {
    expect(await checkPhotoFile(file)).toEqual({ valid: true, format })
  })

  it('rejects a file whose signature is not JPG, PNG or WEBP even if its name and type say JPG', async () => {
    expect(await checkPhotoFile(disguisedGifFile())).toEqual({ valid: false, reason: 'TYPE' })
  })

  it('accepts exactly 5 MB and rejects one byte more', async () => {
    expect(await checkPhotoFile(jpegFile('limite.jpg', MAX_PHOTO_BYTES))).toEqual({ valid: true, format: 'JPG' })
    expect(await checkPhotoFile(jpegFile('grande.jpg', MAX_PHOTO_BYTES + 1))).toEqual({ valid: false, reason: 'SIZE' })
  })
})
