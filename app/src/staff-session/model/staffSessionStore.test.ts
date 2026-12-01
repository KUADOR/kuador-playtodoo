import { afterEach, describe, expect, it } from 'vitest'
import type { StaffSession } from './staffSession'
import { createStaffSessionStore } from './staffSessionStore'

const NOW = 1_000_000
const session: StaffSession = { accessToken: 'token', role: 'OWNER', expiresAt: NOW + 1 }

describe('createStaffSessionStore', () => {
  afterEach(() => window.sessionStorage.clear())

  it('keeps the session in the storage of the tab and clears it', () => {
    const store = createStaffSessionStore(window.sessionStorage, () => NOW)

    store.save(session)
    expect(createStaffSessionStore(window.sessionStorage, () => NOW).read()).toEqual(session)

    store.clear()
    expect(store.read()).toBeNull()
  })

  it('drops an expired session', () => {
    createStaffSessionStore(window.sessionStorage, () => NOW).save(session)

    expect(createStaffSessionStore(window.sessionStorage, () => session.expiresAt).read()).toBeNull()
    expect(window.sessionStorage.length).toBe(0)
  })

  it('ignores a stored value it did not write', () => {
    window.sessionStorage.setItem('playtodoo.staff-session', '{not json')

    expect(createStaffSessionStore(window.sessionStorage, () => NOW).read()).toBeNull()
  })

  it('keeps the session in memory when the browser gives no storage', () => {
    const store = createStaffSessionStore(null, () => NOW)

    store.save(session)

    expect(store.read()).toEqual(session)
  })
})
