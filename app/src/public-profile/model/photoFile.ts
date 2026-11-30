// Rules of a photo file from contracts/public-complexes.openapi.yaml (`uploadPublicProfilePhoto`): JPG, PNG or
// WEBP detected by the file signature (not by the name or the declared type), up to 5 MB. The api checks
// them again; checking here first saves an upload that would be rejected.

export const MAX_PHOTO_BYTES = 5 * 1024 * 1024

export type PhotoFormat = 'JPG' | 'PNG' | 'WEBP'

export type PhotoFileCheck = { valid: true; format: PhotoFormat } | { valid: false; reason: 'TYPE' | 'SIZE' }

const SIGNATURE_BYTES = 12

/** Magic numbers: JPEG `FF D8 FF`; PNG `89 50 4E 47 0D 0A 1A 0A`; WEBP `RIFF····WEBP`. */
export function detectPhotoFormat(header: Uint8Array): PhotoFormat | null {
  const startsWith = (bytes: number[], offset = 0) => bytes.every((byte, index) => header[offset + index] === byte)
  if (startsWith([0xff, 0xd8, 0xff])) return 'JPG'
  if (startsWith([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a])) return 'PNG'
  if (startsWith([0x52, 0x49, 0x46, 0x46]) && startsWith([0x57, 0x45, 0x42, 0x50], 8)) return 'WEBP'
  return null
}

export async function checkPhotoFile(file: Blob): Promise<PhotoFileCheck> {
  if (file.size > MAX_PHOTO_BYTES) return { valid: false, reason: 'SIZE' }
  const header = new Uint8Array(await file.slice(0, SIGNATURE_BYTES).arrayBuffer())
  const format = detectPhotoFormat(header)
  return format ? { valid: true, format } : { valid: false, reason: 'TYPE' }
}
