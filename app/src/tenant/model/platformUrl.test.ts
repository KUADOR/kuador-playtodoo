import { describe, expect, it } from 'vitest'
import { resolveGlobalApiUrl, resolvePlatformUrl } from './platformUrl'

const location = (hostname: string, port = '', protocol = 'https:') => ({ protocol, hostname, port })

describe('resolvePlatformUrl', () => {
  it('uses the configured URL when there is one', () => {
    expect(resolvePlatformUrl('https://staging.example.com/', location('elsol.playtodoo.com'))).toBe(
      'https://staging.example.com/',
    )
  })

  it('falls back to the root domain of the tenant host', () => {
    expect(resolvePlatformUrl(undefined, location('elsol.playtodoo.com'))).toBe('https://playtodoo.com/')
  })

  it('keeps protocol and port of a local tenant host', () => {
    expect(resolvePlatformUrl('', location('elsol.localhost', '5173', 'http:'))).toBe('http://localhost:5173/')
  })

  it('keeps a host that has no subdomain', () => {
    expect(resolvePlatformUrl(undefined, location('localhost', '5173', 'http:'))).toBe('http://localhost:5173/')
  })
})

describe('resolveGlobalApiUrl', () => {
  it('uses the configured URL when there is one', () => {
    expect(resolveGlobalApiUrl('https://api.staging.example.com/api/v1', location('elsol.playtodoo.com'))).toBe(
      'https://api.staging.example.com/api/v1',
    )
  })

  it('falls back to the api label on the root domain of the tenant host', () => {
    expect(resolveGlobalApiUrl(undefined, location('elsol.playtodoo.com'))).toBe('https://api.playtodoo.com/api/v1')
  })

  it('keeps protocol and port of a local tenant host', () => {
    expect(resolveGlobalApiUrl('', location('elsol.localhost', '8000', 'http:'))).toBe('http://api.localhost:8000/api/v1')
  })
})
