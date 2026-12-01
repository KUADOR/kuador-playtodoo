import { describe, expect, it } from 'vitest'
import {
  DESIGN_CATALOG_PATH,
  PUBLIC_PROFILE_MOCK_PATH,
  PUBLIC_PROFILE_PATH,
  PUBLIC_PROFILE_PHOTOS_MOCK_PATH,
  PUBLIC_PROFILE_PHOTOS_PATH,
  resolveRoute,
  SIGN_IN_PATH,
  STAFF_CALENDAR_MOCK_PATH,
  TENANT_STATE_MOCK_PATH,
} from './routes'

describe('resolveRoute', () => {
  it('opens the design catalog in development', () => {
    expect(resolveRoute(DESIGN_CATALOG_PATH, true)).toBe('design-catalog')
  })

  it('never opens the design catalog outside development', () => {
    expect(resolveRoute(DESIGN_CATALOG_PATH, false)).toBe('home')
  })

  it('opens the staff calendar on the api mock only in development', () => {
    expect(resolveRoute(STAFF_CALENDAR_MOCK_PATH, true)).toBe('staff-calendar-mock')
    expect(resolveRoute(STAFF_CALENDAR_MOCK_PATH, false)).toBe('home')
  })

  it('opens the tenant states on the api mock only in development', () => {
    expect(resolveRoute(TENANT_STATE_MOCK_PATH, true)).toBe('tenant-state-mock')
    expect(resolveRoute(TENANT_STATE_MOCK_PATH, false)).toBe('home')
  })

  it('opens both tabs of the public profile on the api mock only in development', () => {
    expect(resolveRoute(PUBLIC_PROFILE_MOCK_PATH, true)).toBe('public-profile-mock')
    expect(resolveRoute(PUBLIC_PROFILE_PHOTOS_MOCK_PATH, true)).toBe('public-profile-mock')
    expect(resolveRoute(PUBLIC_PROFILE_MOCK_PATH, false)).toBe('home')
  })

  it('falls back to home for other paths', () => {
    expect(resolveRoute('/', true)).toBe('home')
  })

  it('serves the sign in and both tabs of the public profile in every build', () => {
    for (const isDevelopment of [true, false]) {
      expect(resolveRoute(SIGN_IN_PATH, isDevelopment)).toBe('sign-in')
      expect(resolveRoute(PUBLIC_PROFILE_PATH, isDevelopment)).toBe('public-profile')
      expect(resolveRoute(PUBLIC_PROFILE_PHOTOS_PATH, isDevelopment)).toBe('public-profile')
    }
  })

  it('opens the start page for any other path', () => {
    expect(resolveRoute('/unknown', false)).toBe('home')
    expect(resolveRoute('/unknown', true)).toBe('home')
  })
})
