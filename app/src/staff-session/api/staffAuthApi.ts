import { sessionOfToken } from '../model/staffSession'
import type { StaffSession } from '../model/staffSession'

/** Same-origin prefix of the api: the complex is resolved from the subdomain the app is served on. */
export const DEFAULT_API_BASE_URL = '/api/v1'

const LOGIN_PATH = '/auth/staff/login'

/** Why the sign in did not open a session. The screen chooses the text the staff member reads. */
export type StaffSignInErrorCode = 'INVALID_CREDENTIALS' | 'TENANT_UNAVAILABLE' | 'NETWORK_ERROR' | 'UNEXPECTED_RESPONSE'

export class StaffSignInError extends Error {
  readonly code: StaffSignInErrorCode

  constructor(code: StaffSignInErrorCode, message: string) {
    super(message)
    this.name = 'StaffSignInError'
    this.code = code
  }
}

export interface StaffAuthApi {
  /** `POST /auth/staff/login` (`loginStaff`) on the host of the complex. Throws `StaffSignInError`. */
  signIn(email: string, password: string): Promise<StaffSession>
}

interface AccessTokenBody {
  accessToken?: unknown
  expiresIn?: unknown
}

const KNOWN_PROBLEMS: readonly StaffSignInErrorCode[] = ['INVALID_CREDENTIALS', 'TENANT_UNAVAILABLE']

/** Adapter of the staff sign in over `fetch`. Credentials go in the body only and are never kept. */
export function createHttpStaffAuthApi(
  baseUrl = DEFAULT_API_BASE_URL,
  fetchFn: typeof fetch = fetch,
  now: () => number = Date.now,
): StaffAuthApi {
  return {
    async signIn(email, password) {
      let response: Response
      try {
        response = await fetchFn(`${baseUrl}${LOGIN_PATH}`, {
          method: 'POST',
          headers: { Accept: 'application/json, application/problem+json', 'Content-Type': 'application/json' },
          body: JSON.stringify({ email, password }),
          credentials: 'omit',
        })
      } catch (cause) {
        throw new StaffSignInError('NETWORK_ERROR', `Request to ${LOGIN_PATH} failed: ${String(cause)}`)
      }
      const body = await readJson<AccessTokenBody & { code?: unknown }>(response)
      if (!response.ok) throw problemOf(response.status, body?.code)
      const session =
        typeof body?.accessToken === 'string' && typeof body.expiresIn === 'number'
          ? sessionOfToken(body.accessToken, body.expiresIn, now())
          : null
      if (!session) throw unexpected(response.status)
      return session
    },
  }
}

function problemOf(status: number, code: unknown): StaffSignInError {
  // A malformed email is rejected before looking for the account: for the person it is the same mistake.
  if (code === 'INVALID_REQUEST') return new StaffSignInError('INVALID_CREDENTIALS', `INVALID_REQUEST (${status}) from ${LOGIN_PATH}`)
  const known = KNOWN_PROBLEMS.find((problem) => problem === code)
  return known ? new StaffSignInError(known, `${known} (${status}) from ${LOGIN_PATH}`) : unexpected(status)
}

function unexpected(status: number): StaffSignInError {
  return new StaffSignInError('UNEXPECTED_RESPONSE', `Unexpected ${status} from ${LOGIN_PATH}`)
}

async function readJson<T>(response: Response): Promise<T | null> {
  try {
    return (await response.json()) as T
  } catch {
    // A body that is not JSON (for example, a proxy error page) is reported as UNEXPECTED_RESPONSE.
    return null
  }
}
