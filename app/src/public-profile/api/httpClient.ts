import { PublicProfileApiError } from './publicProfileApi'
import type { PublicProfileProblemCode } from './publicProfileApi'

const ACCEPT = 'application/json, application/problem+json'
const UNAUTHORIZED = 401

interface ProblemBody {
  code?: PublicProfileProblemCode
}

export interface JsonRequest {
  method?: 'GET' | 'POST' | 'PUT' | 'DELETE'
  /** Serialized as JSON. */
  json?: unknown
  /** Sent as is (multipart). Mutually exclusive with `json`. */
  formData?: FormData
}

export type HttpClient = <T>(path: string, request?: JsonRequest) => Promise<T>

/** The staff session of the complex, sent as a bearer token (`contracts/tenancy.openapi.yaml`). */
export interface BearerAuth {
  /** Token of the current session, or null when nobody is signed in. */
  accessToken(): string | null
  /** The api rejected the token (`401`): the session expired or was revoked. */
  onUnauthenticated(): void
}

/**
 * `fetch` wrapper shared by the adapters of this module: sends the bearer token when there is `auth` (never
 * cookies), maps Problem Details to `PublicProfileApiError` and returns `undefined` for `204 No Content`.
 */
export function createHttpClient(baseUrl: string, fetchFn: typeof fetch, auth?: BearerAuth): HttpClient {
  return async function send<T>(path: string, { method = 'GET', json, formData }: JsonRequest = {}): Promise<T> {
    const headers: Record<string, string> = { Accept: ACCEPT }
    if (json !== undefined) headers['Content-Type'] = 'application/json'
    const accessToken = auth?.accessToken()
    if (accessToken) headers.Authorization = `Bearer ${accessToken}`
    const body = json !== undefined ? JSON.stringify(json) : formData

    let response: Response
    try {
      response = await fetchFn(`${baseUrl}${path}`, { method, headers, body, credentials: 'omit' })
    } catch (cause) {
      throw new PublicProfileApiError('NETWORK_ERROR', `Request to ${path} failed: ${String(cause)}`)
    }
    if (response.status === UNAUTHORIZED) auth?.onUnauthenticated()
    if (!response.ok) throw await toApiError(response, path)
    if (response.status === 204) return undefined as T
    const parsed = await readJson<T>(response)
    if (parsed === null) throw unexpected(response, path)
    return parsed
  }
}

async function toApiError(response: Response, path: string): Promise<PublicProfileApiError> {
  const problem = await readJson<ProblemBody>(response)
  if (!problem?.code) return unexpected(response, path)
  return new PublicProfileApiError(problem.code, `${problem.code} (${response.status}) from ${path}`)
}

function unexpected(response: Response, path: string): PublicProfileApiError {
  return new PublicProfileApiError('UNEXPECTED_RESPONSE', `Unexpected ${response.status} from ${path}`)
}

async function readJson<T>(response: Response): Promise<T | null> {
  try {
    return (await response.json()) as T
  } catch {
    // A body that is not JSON (for example, a proxy error page) is reported by the caller as UNEXPECTED_RESPONSE.
    return null
  }
}
