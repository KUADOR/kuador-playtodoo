import { checkPhotoFile } from '../model/photoFile'
import type { CityWithZones } from './inMemoryLocationsApi'
import { PublicProfileApiError } from './publicProfileApi'
import type {
  MissingProfileItem,
  Photo,
  PhotoList,
  PublicProfile,
  PublicProfileApi,
  PublicProfileErrorCode,
  UpdatePublicProfileRequest,
} from './publicProfileApi'

// Mock of the «Public profile» operations that follows the rules of contracts/public-complexes.openapi.yaml:
// from 1 to 5 photos, the cover is always first, files checked by signature and size, city and zone validated
// against the location catalog. It lets the screens run before the api exists (PLATODO-143).

export const MIN_PHOTOS = 1
export const MAX_PHOTOS = 5

type ProfileData = Omit<PublicProfile, 'complete' | 'missing' | 'visibleInSearch'>

export interface InMemoryPublicProfileApiOptions {
  cities: CityWithZones[]
  profile?: Partial<ProfileData>
  photos?: Photo[]
  latencyMs?: number
  newId?: () => string
  /** Public URL of an uploaded file; the browser mock uses an object URL. */
  urlOf?: (file: File, id: string) => string
  /** Makes the matching upload fail, to see the failed state of a photo in development. */
  failUploadOf?: (file: File) => boolean
}

const EMPTY_PROFILE: ProfileData = {
  name: null,
  address: null,
  neighborhood: null,
  latitude: null,
  longitude: null,
  city: null,
  zone: null,
}

export function createInMemoryPublicProfileApi({
  cities,
  profile: seedProfile = {},
  photos: seedPhotos = [],
  latencyMs = 0,
  newId = () => crypto.randomUUID(),
  urlOf = (_file, id) => `/api/v1/public/complex/photos/${id}`,
  failUploadOf = () => false,
}: InMemoryPublicProfileApiOptions): PublicProfileApi {
  let profile: ProfileData = { ...EMPTY_PROFILE, ...seedProfile }
  let photos: Photo[] = seedPhotos.map((photo) => ({ ...photo }))

  const respond = <T>(produce: () => T | Promise<T>): Promise<T> =>
    new Promise((resolve, reject) => {
      setTimeout(() => {
        Promise.resolve()
          .then(produce)
          .then((value) => resolve(structuredClone(value)), reject)
      }, latencyMs)
    })

  const fail = (code: PublicProfileErrorCode): never => {
    throw new PublicProfileApiError(code, `${code} from the in-memory public profile`)
  }

  function missingItems(): MissingProfileItem[] {
    const missing: MissingProfileItem[] = []
    if (!profile.name) missing.push('NAME')
    if (!profile.address) missing.push('ADDRESS')
    if (profile.latitude === null || profile.longitude === null) missing.push('LOCATION_POINT')
    if (!profile.zone) missing.push('ZONE')
    if (photos.length < MIN_PHOTOS) missing.push('PHOTO')
    return missing
  }

  function currentProfile(): PublicProfile {
    const missing = missingItems()
    return { ...profile, complete: missing.length === 0, missing, visibleInSearch: missing.length === 0 }
  }

  const photoList = (): PhotoList => ({
    photos: photos.map((photo, index) => ({ ...photo, cover: index === 0 })),
    minPhotos: MIN_PHOTOS,
    maxPhotos: MAX_PHOTOS,
  })

  function indexOfPhoto(photoId: string): number {
    const index = photos.findIndex(({ id }) => id === photoId)
    return index === -1 ? fail('PHOTO_NOT_FOUND') : index
  }

  function update(request: UpdatePublicProfileRequest): PublicProfile {
    if (!request.name.trim() || !request.address.trim()) fail('VALIDATION_FAILED')
    const city = cities.find(({ id }) => id === request.cityId)
    const zone = city?.zones.find(({ id }) => id === request.zoneId)
    if (!city || !zone) return fail('LOCATION_INVALID')
    profile = {
      name: request.name,
      address: request.address,
      neighborhood: request.neighborhood,
      latitude: request.latitude,
      longitude: request.longitude,
      city: { id: city.id, name: city.name },
      zone: { id: zone.id, name: zone.name },
    }
    return currentProfile()
  }

  async function upload(file: File): Promise<Photo> {
    const check = await checkPhotoFile(file)
    if (!check.valid) fail(check.reason === 'SIZE' ? 'PHOTO_TOO_LARGE' : 'PHOTO_TYPE_NOT_ALLOWED')
    if (photos.length >= MAX_PHOTOS) fail('PHOTO_LIMIT_REACHED')
    if (failUploadOf(file)) fail('NETWORK_ERROR')
    const id = newId()
    const photo: Photo = { id, url: urlOf(file, id), cover: photos.length === 0 }
    photos = [...photos, photo]
    return photo
  }

  function remove(photoId: string): void {
    const index = indexOfPhoto(photoId)
    if (photos.length <= MIN_PHOTOS) fail('PHOTO_MINIMUM_REQUIRED')
    photos = photos.filter((_, position) => position !== index)
  }

  function reorder(photoIds: string[]): PhotoList {
    const sameSet = photoIds.length === photos.length && new Set(photoIds).size === photoIds.length
    if (!sameSet || photoIds.some((id) => !photos.some((photo) => photo.id === id))) fail('VALIDATION_FAILED')
    if (photoIds[0] !== photos[0]?.id) fail('VALIDATION_FAILED')
    photos = photoIds.map((id) => photos[indexOfPhoto(id)])
    return photoList()
  }

  function setCover(photoId: string): PhotoList {
    const index = indexOfPhoto(photoId)
    photos = [photos[index], ...photos.filter((_, position) => position !== index)]
    return photoList()
  }

  return {
    getProfile: () => respond(currentProfile),
    updateProfile: (request) => respond(() => update(request)),
    listPhotos: () => respond(photoList),
    uploadPhoto: (file) => respond(() => upload(file)),
    deletePhoto: (photoId) => respond(() => remove(photoId)),
    reorderPhotos: (photoIds) => respond(() => reorder(photoIds)),
    setCoverPhoto: (photoId) => respond(() => setCover(photoId)),
  }
}
