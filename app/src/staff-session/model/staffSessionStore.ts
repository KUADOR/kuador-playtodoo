import type { StaffSession } from './staffSession'

const STORAGE_KEY = 'playtodoo.staff-session'

export interface StaffSessionStore {
  /** The stored session, or null when there is none or it expired. */
  read(): StaffSession | null
  save(session: StaffSession): void
  clear(): void
}

/**
 * Keeps the staff session for the browser tab, as the backoffice does with its token: `sessionStorage` survives a
 * reload but not closing the tab, and is never shared with another complex because each one has its own origin.
 * Without storage (private modes that block it) the session lives in memory only.
 */
export function createStaffSessionStore(storage: Storage | null, now: () => number = Date.now): StaffSessionStore {
  let inMemory: StaffSession | null = null

  function readStored(): StaffSession | null {
    if (!storage) return inMemory
    const stored = storage.getItem(STORAGE_KEY)
    if (!stored) return null
    try {
      return JSON.parse(stored) as StaffSession
    } catch {
      // A value this app did not write: it is dropped below as if there were no session.
      return null
    }
  }

  const store: StaffSessionStore = {
    read() {
      const session = readStored()
      if (session && session.expiresAt > now()) return session
      if (session) store.clear()
      return null
    },
    save(session) {
      inMemory = session
      storage?.setItem(STORAGE_KEY, JSON.stringify(session))
    },
    clear() {
      inMemory = null
      storage?.removeItem(STORAGE_KEY)
    },
  }
  return store
}
