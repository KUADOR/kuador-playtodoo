// Files with real signatures for the tests of the photo rules.

const JPEG_HEADER = [0xff, 0xd8, 0xff, 0xe0]
const PNG_HEADER = [0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]
const WEBP_HEADER = [0x52, 0x49, 0x46, 0x46, 0x00, 0x00, 0x00, 0x00, 0x57, 0x45, 0x42, 0x50]
const GIF_HEADER = [0x47, 0x49, 0x46, 0x38, 0x39, 0x61]

function fileWith(header: number[], name: string, type: string, size = header.length): File {
  const bytes = new Uint8Array(size)
  bytes.set(header)
  return new File([bytes], name, { type })
}

export const jpegFile = (name = 'cancha.jpg', size?: number) => fileWith(JPEG_HEADER, name, 'image/jpeg', size)
export const pngFile = (name = 'cancha.png') => fileWith(PNG_HEADER, name, 'image/png')
export const webpFile = (name = 'cancha.webp') => fileWith(WEBP_HEADER, name, 'image/webp')
/** A GIF renamed to `.jpg`: the name and the declared type lie, the signature does not. */
export const disguisedGifFile = (name = 'disfrazada.jpg') => fileWith(GIF_HEADER, name, 'image/jpeg')
