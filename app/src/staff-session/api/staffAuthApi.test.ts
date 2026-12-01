import { describe, expect, it, vi } from 'vitest'
import { staffToken } from '../test/tokens'
import { createHttpStaffAuthApi, StaffSignInError } from './staffAuthApi'

const NOW = 1_000_000

const json = (status: number, body: unknown) => new Response(JSON.stringify(body), { status, headers: { 'Content-Type': 'application/json' } })

function fetchReturning(response: Response | Error) {
  return vi.fn<typeof fetch>(() => (response instanceof Error ? Promise.reject(response) : Promise.resolve(response)))
}

async function signInError(response: Response | Error) {
  const error = await createHttpStaffAuthApi('/api/v1', fetchReturning(response), () => NOW)
    .signIn('owner@example.test', 'secret')
    .catch((caught: unknown) => caught)
  expect(error).toBeInstanceOf(StaffSignInError)
  return (error as StaffSignInError).code
}

describe('createHttpStaffAuthApi', () => {
  it('signs in on the host of the complex and opens a session with the role of the token', async () => {
    const token = staffToken('ADMIN')
    const fetchFn = fetchReturning(json(200, { accessToken: token, tokenType: 'Bearer', expiresIn: 3600 }))

    const session = await createHttpStaffAuthApi('/api/v1', fetchFn, () => NOW).signIn('admin@example.test', 'secret')

    const [url, init] = fetchFn.mock.calls[0]
    expect(url).toBe('/api/v1/auth/staff/login')
    expect(init).toMatchObject({ method: 'POST', credentials: 'omit' })
    expect(JSON.parse(init?.body as string)).toEqual({ email: 'admin@example.test', password: 'secret' })
    expect(session).toEqual({ accessToken: token, role: 'ADMIN', expiresAt: NOW + 3_600_000 })
  })

  it.each([
    [json(401, { code: 'INVALID_CREDENTIALS' }), 'INVALID_CREDENTIALS'],
    [json(400, { code: 'INVALID_REQUEST' }), 'INVALID_CREDENTIALS'],
    [json(403, { code: 'TENANT_UNAVAILABLE' }), 'TENANT_UNAVAILABLE'],
    [json(500, { code: 'INTERNAL_ERROR' }), 'UNEXPECTED_RESPONSE'],
    [new Response('<html>Bad gateway</html>', { status: 502 }), 'UNEXPECTED_RESPONSE'],
    [json(200, { accessToken: 'not-a-token', expiresIn: 3600 }), 'UNEXPECTED_RESPONSE'],
    [new TypeError('Failed to fetch'), 'NETWORK_ERROR'],
  ])('maps a failed sign in to its code (%#)', async (response, code) => {
    expect(await signInError(response)).toBe(code)
  })
})
