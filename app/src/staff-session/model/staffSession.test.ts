import { describe, expect, it } from 'vitest'
import { staffToken } from '../test/tokens'
import { canEditPublicProfile, canReadPublicProfile, sessionOfToken } from './staffSession'

const NOW = 1_000_000

describe('sessionOfToken', () => {
  it('keeps the token, the role of its claim and when it expires', () => {
    const token = staffToken('OWNER')

    expect(sessionOfToken(token, 3600, NOW)).toEqual({ accessToken: token, role: 'OWNER', expiresAt: NOW + 3_600_000 })
  })

  it.each([['a token of another kind', staffToken('SUPER_ADMIN')], ['a value that is not a JWT', 'not-a-token'], ['a payload that is not JSON', 'a.b.c']])(
    'rejects %s',
    (_, token) => {
      expect(sessionOfToken(token, 3600, NOW)).toBeNull()
    },
  )
})

describe('public profile permissions (D16)', () => {
  it('lets the owner edit, the admin read and the rest of the staff neither', () => {
    expect([canReadPublicProfile('OWNER'), canEditPublicProfile('OWNER')]).toEqual([true, true])
    expect([canReadPublicProfile('ADMIN'), canEditPublicProfile('ADMIN')]).toEqual([true, false])
    expect([canReadPublicProfile('STAFF'), canEditPublicProfile('STAFF')]).toEqual([false, false])
  })
})
