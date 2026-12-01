// Port of the «Public profile» operations of contracts/public-complexes.openapi.yaml (tenant host, staff token).
// Screens depend on this interface; the HTTP adapter and the in-memory mock implement it.

export interface LocationRef {
  id: string
  name: string
}

/** What the profile lacks to be visible in the search (`MissingProfileItem`). */
export type MissingProfileItem = 'NAME' | 'ADDRESS' | 'LOCATION_POINT' | 'ZONE' | 'PHOTO'

export interface PublicProfile {
  name: string | null
  address: string | null
  neighborhood: string | null
  latitude: number | null
  longitude: number | null
  city: LocationRef | null
  zone: LocationRef | null
  complete: boolean
  missing: MissingProfileItem[]
  visibleInSearch: boolean
}

export interface UpdatePublicProfileRequest {
  name: string
  address: string
  neighborhood: string | null
  latitude: number
  longitude: number
  cityId: string
  zoneId: string
}

export interface Photo {
  id: string
  /** Public URL on the host of the complex. */
  url: string
  /** The cover is always the first photo. */
  cover: boolean
}

export interface PhotoList {
  photos: Photo[]
  minPhotos: number
  maxPhotos: number
}

/** `code` values of the contract's Problem Details that this screen can receive. */
export type PublicProfileProblemCode =
  | 'TENANT_NOT_FOUND'
  | 'TENANT_UNAVAILABLE'
  | 'INVALID_REQUEST'
  | 'UNAUTHENTICATED'
  | 'FORBIDDEN'
  | 'VALIDATION_FAILED'
  | 'LOCATION_INVALID'
  | 'PHOTO_NOT_FOUND'
  | 'PHOTO_TYPE_NOT_ALLOWED'
  | 'PHOTO_TOO_LARGE'
  | 'PHOTO_LIMIT_REACHED'
  | 'PHOTO_MINIMUM_REQUIRED'
  /** From the chained lists of contracts/locations.openapi.yaml. */
  | 'CITY_NOT_FOUND'

/** Failures that do not come with a Problem Details body. */
export type TransportErrorCode = 'NETWORK_ERROR' | 'UNEXPECTED_RESPONSE'

export type PublicProfileErrorCode = PublicProfileProblemCode | TransportErrorCode

/** Error of any public profile or locations call. Screens map `code` to the text the user reads. */
export class PublicProfileApiError extends Error {
  readonly code: PublicProfileErrorCode

  constructor(code: PublicProfileErrorCode, message: string) {
    super(message)
    this.name = 'PublicProfileApiError'
    this.code = code
  }
}

export interface PublicProfileApi {
  getProfile(): Promise<PublicProfile>
  updateProfile(request: UpdatePublicProfileRequest): Promise<PublicProfile>
  listPhotos(): Promise<PhotoList>
  /** Adds the photo last, or as the cover when it is the first one. */
  uploadPhoto(file: File): Promise<Photo>
  deletePhoto(photoId: string): Promise<void>
  /** `photoIds` lists every current photo exactly once. The cover does not change. */
  reorderPhotos(photoIds: string[]): Promise<PhotoList>
  /** The photo becomes the cover and moves to the first position. */
  setCoverPhoto(photoId: string): Promise<PhotoList>
}
