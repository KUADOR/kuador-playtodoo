import { createHttpClient } from './httpClient'
import type { Photo, PhotoList, PublicProfile, PublicProfileApi } from './publicProfileApi'

/** Same-origin prefix of the api: the tenant is resolved from the subdomain the app is served on. */
export const DEFAULT_API_BASE_URL = '/api/v1'

const PROFILE_PATH = '/public-profile'
const PHOTOS_PATH = `${PROFILE_PATH}/photos`

/**
 * Adapter of the «Public profile» operations over `fetch`. The staff session travels with the request
 * (`credentials: 'include'`); how the complex web signs in is [POR DEFINIR] by Identity and Access.
 */
export function createHttpPublicProfileApi(baseUrl = DEFAULT_API_BASE_URL, fetchFn: typeof fetch = fetch): PublicProfileApi {
  const send = createHttpClient(baseUrl, fetchFn, 'include')
  const photoPath = (photoId: string) => `${PHOTOS_PATH}/${encodeURIComponent(photoId)}`

  return {
    getProfile: () => send<PublicProfile>(PROFILE_PATH),
    updateProfile: (request) => send<PublicProfile>(PROFILE_PATH, { method: 'PUT', json: request }),
    listPhotos: () => send<PhotoList>(PHOTOS_PATH),
    uploadPhoto: (file) => {
      const formData = new FormData()
      formData.append('file', file)
      return send<Photo>(PHOTOS_PATH, { method: 'POST', formData })
    },
    deletePhoto: (photoId) => send<void>(photoPath(photoId), { method: 'DELETE' }),
    reorderPhotos: (photoIds) => send<PhotoList>(`${PHOTOS_PATH}/order`, { method: 'PUT', json: { photoIds } }),
    setCoverPhoto: (photoId) => send<PhotoList>(`${photoPath(photoId)}/cover`, { method: 'PUT' }),
  }
}
