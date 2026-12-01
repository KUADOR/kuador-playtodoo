import { describe, expect, it, vi } from 'vitest'
import { jpegFile } from '../test/photoFiles'
import { createHttpLocationsApi } from './httpLocationsApi'
import { createHttpPublicProfileApi } from './httpPublicProfileApi'
import { PublicProfileApiError } from './publicProfileApi'

const json = (status: number, body: unknown, type = 'application/json') =>
  new Response(JSON.stringify(body), { status, headers: { 'Content-Type': type } })

function fetchReturning(response: Response | Error) {
  return vi.fn<typeof fetch>(() => (response instanceof Error ? Promise.reject(response) : Promise.resolve(response)))
}

const auth = { accessToken: () => 'staff-token', onUnauthenticated: vi.fn() }

describe('createHttpPublicProfileApi', () => {
  it('reads the profile on the host of the complex with the bearer token of the staff session, never cookies', async () => {
    const fetchFn = fetchReturning(json(200, { name: 'Canchas El Sol' }))

    await createHttpPublicProfileApi(auth, '/api/v1', fetchFn).getProfile()

    expect(fetchFn).toHaveBeenCalledWith('/api/v1/public-profile', expect.objectContaining({ method: 'GET', credentials: 'omit' }))
    expect(fetchFn.mock.calls[0][1]?.headers).toMatchObject({ Authorization: 'Bearer staff-token' })
  })

  it('sends no Authorization header without a session', async () => {
    const fetchFn = fetchReturning(json(200, { name: 'Canchas El Sol' }))
    const signedOut = { accessToken: () => null, onUnauthenticated: vi.fn() }

    await createHttpPublicProfileApi(signedOut, '/api/v1', fetchFn).getProfile()

    expect(fetchFn.mock.calls[0][1]?.headers).not.toHaveProperty('Authorization')
  })

  it('tells the session when the api rejects the token, and still fails the request', async () => {
    const onUnauthenticated = vi.fn()
    const fetchFn = fetchReturning(json(401, { code: 'UNAUTHENTICATED' }, 'application/problem+json'))

    const error = await createHttpPublicProfileApi({ accessToken: () => 'expired', onUnauthenticated }, '/api/v1', fetchFn)
      .getProfile()
      .catch((caught: unknown) => caught)

    expect(onUnauthenticated).toHaveBeenCalledOnce()
    expect((error as PublicProfileApiError).code).toBe('UNAUTHENTICATED')
  })

  it('sends the profile as JSON with PUT', async () => {
    const fetchFn = fetchReturning(json(200, {}))
    const request = { name: 'Canchas El Sol', address: 'Av. Amazonas', neighborhood: null, latitude: -0.1765, longitude: -78.4802, cityId: 'c', zoneId: 'z' }

    await createHttpPublicProfileApi(auth, '/api/v1', fetchFn).updateProfile(request)

    const [, init] = fetchFn.mock.calls[0]
    expect(init).toMatchObject({ method: 'PUT', body: JSON.stringify(request) })
    expect(init?.headers).toMatchObject({ 'Content-Type': 'application/json' })
  })

  it('uploads a photo as multipart with the field «file» and lets the browser set the boundary', async () => {
    const fetchFn = fetchReturning(json(201, { id: 'p1', url: '/p1', cover: true }))
    const file = jpegFile()

    await createHttpPublicProfileApi(auth, '/api/v1', fetchFn).uploadPhoto(file)

    const [url, init] = fetchFn.mock.calls[0]
    expect(url).toBe('/api/v1/public-profile/photos')
    const body = init?.body as FormData | undefined
    expect(body?.get('file')).toBe(file)
    expect(init?.headers).not.toHaveProperty('Content-Type')
  })

  it('calls the photo operations of the contract', async () => {
    const fetchFn = vi.fn<typeof fetch>(() => Promise.resolve(json(200, { photos: [] })))
    const api = createHttpPublicProfileApi(auth, '/api/v1', fetchFn)

    await api.reorderPhotos(['b', 'a'])
    await api.setCoverPhoto('b')

    expect(fetchFn.mock.calls.map(([url, init]) => `${init?.method} ${url}`)).toEqual([
      'PUT /api/v1/public-profile/photos/order',
      'PUT /api/v1/public-profile/photos/b/cover',
    ])
    expect(fetchFn.mock.calls[0][1]?.body).toBe(JSON.stringify({ photoIds: ['b', 'a'] }))
  })

  it('accepts the empty 204 of a deletion', async () => {
    const fetchFn = fetchReturning(new Response(null, { status: 204 }))

    await expect(createHttpPublicProfileApi(auth, '/api/v1', fetchFn).deletePhoto('p 1')).resolves.toBeUndefined()
    expect(fetchFn.mock.calls[0]).toEqual(['/api/v1/public-profile/photos/p%201', expect.objectContaining({ method: 'DELETE' })])
  })

  it.each([
    [json(422, { code: 'PHOTO_LIMIT_REACHED' }, 'application/problem+json'), 'PHOTO_LIMIT_REACHED'],
    [json(413, { code: 'PHOTO_TOO_LARGE' }, 'application/problem+json'), 'PHOTO_TOO_LARGE'],
    [new Response('<html>Bad gateway</html>', { status: 502 }), 'UNEXPECTED_RESPONSE'],
    [new TypeError('Failed to fetch'), 'NETWORK_ERROR'],
  ])('maps a failure to its code (%#)', async (response, code) => {
    const error = await createHttpPublicProfileApi(auth, '/api/v1', fetchReturning(response)).uploadPhoto(jpegFile()).catch((caught: unknown) => caught)

    expect(error).toBeInstanceOf(PublicProfileApiError)
    expect((error as PublicProfileApiError).code).toBe(code)
  })
})

describe('createHttpLocationsApi', () => {
  it('reads the chained lists on the global host without credentials', async () => {
    const fetchFn = vi.fn<typeof fetch>(() => Promise.resolve(json(200, [])))
    const api = createHttpLocationsApi('https://api.playtodoo.com/api/v1', fetchFn)

    await api.listCities()
    await api.listZones('0a1b')

    expect(fetchFn.mock.calls.map(([url]) => url)).toEqual([
      'https://api.playtodoo.com/api/v1/public/locations/cities',
      'https://api.playtodoo.com/api/v1/public/locations/cities/0a1b/zones',
    ])
    expect(fetchFn.mock.calls[0][1]).toMatchObject({ credentials: 'omit' })
  })
})
